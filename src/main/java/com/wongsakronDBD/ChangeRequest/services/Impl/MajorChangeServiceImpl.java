package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.SystemCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.MajorChangeService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.services.Impl.workflow.MajorChangeWorkflow;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Orchestrator ของ Major Change (ISMS-3FM-011)
 * กฎ transition/สิทธิ์อ้างจาก {@link MajorChangeWorkflow} เท่านั้น
 * โครงสร้าง/ผลลัพธ์เหมือน Minor (REJECTED/CLOSED_FAILED/CLOSED_SUCCESS/CANCELLED) + ขั้น CAB
 */
@Service
public class MajorChangeServiceImpl implements MajorChangeService {

    private final ChangeRequestRepository changeRequestRepository;
    private final ChangeMeetingRepository changeMeetingRepository;
    private final ImpactAnalysisRepository impactAnalysisRepository;
    private final ChangeRequestAssigneeRepository assigneeRepository;
    private final ApprovalRepository approvalRepository;
    private final ExecutionResultRepository executionResultRepository;
    private final MajorPlanRepository majorPlanRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final StatusHistoryService statusHistoryService;
    private final MajorChangeWorkflow workflow;
    private final ChangeRequestService changeRequestService;

    public MajorChangeServiceImpl(ChangeRequestRepository changeRequestRepository,
                                  ChangeMeetingRepository changeMeetingRepository,
                                  ImpactAnalysisRepository impactAnalysisRepository,
                                  ChangeRequestAssigneeRepository assigneeRepository,
                                  ApprovalRepository approvalRepository,
                                  ExecutionResultRepository executionResultRepository,
                                  MajorPlanRepository majorPlanRepository,
                                  AttachmentRepository attachmentRepository,
                                  UserRepository userRepository,
                                  StatusHistoryService statusHistoryService,
                                  MajorChangeWorkflow workflow,
                                  ChangeRequestService changeRequestService) {
        this.changeRequestRepository = changeRequestRepository;
        this.changeMeetingRepository = changeMeetingRepository;
        this.impactAnalysisRepository = impactAnalysisRepository;
        this.assigneeRepository = assigneeRepository;
        this.approvalRepository = approvalRepository;
        this.executionResultRepository = executionResultRepository;
        this.majorPlanRepository = majorPlanRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.statusHistoryService = statusHistoryService;
        this.workflow = workflow;
        this.changeRequestService = changeRequestService;
    }

    /* ============================ guards ============================ */

    private ChangeRequest requireMajor(UUID id, User user) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!workflow.applies(cr)) {
            throw new IllegalStateException("คำร้องนี้ไม่ใช่ประเภท Major Change");
        }
        if (!changeRequestService.canView(id, user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงคำร้องนี้");
        }
        return cr;
    }

    private boolean isAdmin(User u) {
        return u != null && u.getRoles() != null && u.getRoles().stream()
                .anyMatch(r -> r.getRole() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role.ADMIN);
    }

    private void requireAction(MajorChangeWorkflow.Action action, ChangeRequest cr, User user) {
        if (isAdmin(user)) {
            return; // ADMIN ทำได้ทุกขั้น (superuser)
        }
        if (!workflow.roleAllowed(action, user)) {
            throw new AccessDeniedException("บทบาทของคุณไม่มีสิทธิ์ดำเนินการขั้นนี้ (" + action + ")");
        }
        if (!workflow.canFrom(action, cr.getStatus())) {
            throw new IllegalStateException("คำร้องไม่ได้อยู่ในขั้นที่ดำเนินการนี้ได้ (สถานะปัจจุบัน: "
                    + cr.getStatus() + ")");
        }
    }

    private boolean isAssignedAssignee(ChangeRequest cr, User user) {
        return assigneeRepository.findByChangeRequestChangeId(cr.getChangeId()).stream()
                .anyMatch(a -> a.getUser() != null && user != null && a.getUser().getId().equals(user.getId()));
    }

    private void requireAssignedAssignee(ChangeRequest cr, User user) {
        if (!isAssignedAssignee(cr, user)) {
            throw new AccessDeniedException("เฉพาะผู้รับผิดชอบ (Assignee) ที่ถูกมอบหมายของคำร้องนี้เท่านั้น");
        }
    }

    private void moveTo(MajorChangeWorkflow.Action action, ChangeRequest cr, User user, ChangeStatus to, String note) {
        moveTo(action, cr, user, to, note, false);
    }

    private void moveTo(MajorChangeWorkflow.Action action, ChangeRequest cr, User user, ChangeStatus to, String note,
                        boolean notifyOnSameStatus) {
        if (!isAdmin(user) && !workflow.canTransition(action, cr.getStatus(), to)) {
            throw new IllegalStateException("transition นี้ไม่อยู่ในตารางของ Major: " + cr.getStatus() + " → " + to);
        }
        ChangeStatus from = cr.getStatus();
        cr.setStatus(to);
        changeRequestRepository.save(cr);
        if (notifyOnSameStatus) {
            statusHistoryService.recordNotifying(cr, from, to, user, note);
        } else {
            statusHistoryService.record(cr, from, to, user, note);
        }
    }

    private ChangeMeeting meetingOf(ChangeRequest cr) {
        return changeMeetingRepository.findByChangeRequestChangeId(cr.getChangeId()).orElseGet(() -> {
            ChangeMeeting m = new ChangeMeeting();
            m.setChangeRequest(cr);
            return m;
        });
    }

    private ImpactAnalyses analysisOf(ChangeRequest cr) {
        return impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId()).orElseGet(() -> {
            ImpactAnalyses ia = new ImpactAnalyses();
            ia.setChangeRequest(cr);
            ia.setAnalyzedBy(cr.getRequester());
            return ia;
        });
    }

    private int currentRound(ChangeRequest cr) {
        return majorPlanRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(cr.getChangeId())
                .map(MajorPlan::getRound).orElse(1);
    }

    private MajorPlan latestPlan(ChangeRequest cr) {
        return majorPlanRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(cr.getChangeId()).orElse(null);
    }

    private void ensurePlanRound(ChangeRequest cr, User user, int round) {
        boolean exists = majorPlanRepository.findByChangeRequestChangeIdOrderByRoundAsc(cr.getChangeId()).stream()
                .anyMatch(p -> p.getRound() == round);
        if (!exists) {
            MajorPlan p = new MajorPlan();
            p.setChangeRequest(cr);
            p.setRound(round);
            p.setCreatedBy(user);
            majorPlanRepository.save(p);
        }
    }

    private ExecutionResults latestExecution(ChangeRequest cr) {
        List<ExecutionResults> list = executionResultRepository.findByChangeRequestChangeId(cr.getChangeId());
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    /* ============================ actions ============================ */

    @Override
    @Transactional(readOnly = true)
    public MajorStateDto getState(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        MajorStateDto s = new MajorStateDto();
        s.setChangeType(cr.getChangeType() != null ? cr.getChangeType().name() : null);
        s.setStatus(cr.getStatus() != null ? cr.getStatus().name() : null);
        s.setRound(currentRound(cr));

        changeMeetingRepository.findByChangeRequestChangeId(changeRequestId).ifPresent(m -> {
            s.setMeetingDate(m.getMeetingDate());
            s.setMeetingTime(m.getMeetingTime());
            s.setLocation(m.getLocation());
            s.setCabAttendees(m.getCabAttendees());
            s.setAgenda(m.getAgenda());
            s.setMinutes(m.getMinutes());
            s.setResolution(m.getResolution());
        });

        impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).ifPresent(ia -> {
            s.setSystemCategory(ia.getSystemCategory() != null ? ia.getSystemCategory().name() : null);
            s.setAffectedSystems(ia.getAffectedSystems());
            s.setRisks(ia.getRisks());
            s.setPotentialImpact(ia.getPotentialImpact());
            s.setMitigationMeasures(ia.getMitigationMeasures());
            s.setChangePlanDetail(ia.getChangePlanDetail());
            s.setHasChangePlan(ia.isHasChangePlan());
            s.setRollbackPlanDetail(ia.getRollbackPlanDetail());
            s.setHasRollbackPlan(ia.isHasRollbackPlan());
            s.setHasBackupPlan(ia.isHasBackupPlan());
            s.setBackupDetail(ia.getBackupDetail());
            s.setOtherDetail(ia.getOtherDetail());
        });

        for (ChangeRequestAssignee a : assigneeRepository.findByChangeRequestChangeId(changeRequestId)) {
            MajorStateDto.Assignee dto = new MajorStateDto.Assignee();
            dto.setUserId(a.getUser() != null ? a.getUser().getId().toString() : null);
            dto.setFullName(a.getUser() != null ? a.getUser().getFullName() : null);
            dto.setDuty(a.getDuty());
            s.getAssignees().add(dto);
        }

        for (MajorPlan p : majorPlanRepository.findByChangeRequestChangeIdOrderByRoundAsc(changeRequestId)) {
            MajorStateDto.Plan dto = new MajorStateDto.Plan();
            dto.setRound(p.getRound());
            dto.setChangePlanDetail(p.getChangePlanDetail());
            dto.setRollbackPlanDetail(p.getRollbackPlanDetail());
            dto.setHasChangePlan(p.isHasChangePlan());
            dto.setHasRollbackPlan(p.isHasRollbackPlan());
            dto.setCreatedAt(p.getCreatedAt());
            s.getPlans().add(dto);
        }

        for (Approvals ap : approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(changeRequestId)) {
            MajorStateDto.CabDecision d = new MajorStateDto.CabDecision();
            d.setApproverName(ap.getApprover() != null ? ap.getApprover().getFullName() : null);
            d.setDecision(ap.getDecision() != null ? ap.getDecision().name() : null);
            d.setReason(ap.getReason());
            d.setRound(ap.getRound());
            d.setDecidedAt(ap.getDecidedAt());
            s.getCabDecisions().add(d);
        }

        ExecutionResults r = latestExecution(cr);
        if (r != null) {
            s.setExecutionSuccess(Boolean.TRUE.equals(r.getSuccess()));
            s.setExecutionFailureReason(r.getFailureReason());
            s.setRollbackPerformed(r.getRollbackPerformed());
            s.setExecutionNotes(r.getNotes());
            s.setExecutionDate(r.getExecutionDate());
            s.setExecutionRound(r.getRound());
        }
        return s;
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto scheduleMeeting(UUID changeRequestId, MajorMeetingDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.SCHEDULE_MEETING, cr, currentUser);

        if (dto.getMeetingDate() == null || dto.getMeetingTime() == null || blank(dto.getLocation())) {
            throw new IllegalArgumentException("กรุณากรอกวัน เวลา และสถานที่ประชุม CAB ให้ครบ");
        }
        ChangeMeeting m = meetingOf(cr);
        m.setMeetingDate(dto.getMeetingDate());
        m.setMeetingTime(dto.getMeetingTime());
        m.setLocation(dto.getLocation());
        m.setCabAttendees(dto.getCabAttendees());
        m.setAgenda(dto.getAgenda());
        changeMeetingRepository.save(m);
        cr.setMeeting(m); // ให้ resolver เห็นรายชื่อ CAB ผู้เข้าประชุมตอนส่งแจ้งเตือนนัดประชุม

        moveTo(MajorChangeWorkflow.Action.SCHEDULE_MEETING, cr, currentUser,
                ChangeStatus.CAB_MEETING_SCHEDULED, "นัดประชุม CAB และกรอกข้อมูลการประชุม", true);
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto recordAnalysis(UUID changeRequestId, MajorAnalysisDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.RECORD_ANALYSIS, cr, currentUser);

        if (blank(dto.getAffectedSystems()) || blank(dto.getRisks())
                || blank(dto.getMitigationMeasures())) {
            throw new IllegalArgumentException("กรุณากรอกผลวิเคราะห์ผลกระทบ (ระบบที่เกี่ยวข้อง/ภาวะเสี่ยง/มาตรการ) ให้ครบ");
        }
        if (cr.getImpactLevel() == null) {
            throw new IllegalArgumentException("ยังไม่ได้กำหนดระดับผลกระทบ (impactLevel) ในขั้นจัดประเภท");
        }
        if (dto.getAssignees() == null || dto.getAssignees().isEmpty()) {
            throw new IllegalArgumentException("กรุณากำหนดผู้รับผิดชอบ (Assignee) อย่างน้อย 1 คน");
        }

        ImpactAnalyses ia = analysisOf(cr);
        if (dto.getSystemCategory() != null && !dto.getSystemCategory().isBlank()) {
            ia.setSystemCategory(SystemCategory.valueOf(dto.getSystemCategory()));
        }
        ia.setAffectedSystems(dto.getAffectedSystems());
        ia.setRisks(dto.getRisks());
        ia.setPotentialImpact(dto.getPotentialImpact());
        ia.setMitigationMeasures(dto.getMitigationMeasures());
        // ล็อกผู้ลงนามวิเคราะห์ (คนแรก) — แก้ไขภายหลังไม่เปลี่ยนผู้ลงนาม/วันที่
        if (ia.getImpactId() == null) {
            ia.setAnalyzedBy(currentUser); // ผู้กรอกผลกระทบจริง (CM หรือ SO)
        }
        impactAnalysisRepository.save(ia);

        assigneeRepository.deleteAll(assigneeRepository.findByChangeRequestChangeId(changeRequestId));
        for (MajorAnalysisDto.Assignee a : dto.getAssignees()) {
            if (a.getUserId() == null) {
                continue;
            }
            User au = userRepository.findById(a.getUserId())
                    .orElseThrow(() -> new IllegalArgumentException("ไม่พบผู้ใช้ Assignee: " + a.getUserId()));
            ChangeRequestAssignee entity = new ChangeRequestAssignee();
            entity.setChangeRequest(cr);
            entity.setUser(au);
            entity.setDuty(a.getDuty());
            entity.setAssignedBy(currentUser.getUsername());
            assigneeRepository.save(entity);
        }

        moveTo(MajorChangeWorkflow.Action.RECORD_ANALYSIS, cr, currentUser,
                ChangeStatus.CAB_ANALYZING, "กรอกผลวิเคราะห์ผลกระทบและกำหนดผู้รับผิดชอบ");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto recordMinutes(UUID changeRequestId, MajorMinutesDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.RECORD_MINUTES, cr, currentUser);

        if (blank(dto.getMinutes())) {
            throw new IllegalArgumentException("กรุณาบันทึกรายงานการประชุม");
        }
        ChangeMeeting m = meetingOf(cr);
        m.setMinutes(dto.getMinutes());
        m.setResolution(dto.getResolution());
        changeMeetingRepository.save(m);

        ensurePlanRound(cr, currentUser, 1);
        moveTo(MajorChangeWorkflow.Action.RECORD_MINUTES, cr, currentUser,
                ChangeStatus.PLAN_PREPARATION, "บันทึกการประชุม/มติ — เริ่มจัดทำแผนการดำเนินงาน");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto savePlan(UUID changeRequestId, MajorPlanDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.SAVE_PLAN, cr, currentUser);

        MajorPlan p = latestPlan(cr);
        if (p == null) {
            ensurePlanRound(cr, currentUser, 1);
            p = latestPlan(cr);
        }
        p.setHasChangePlan(dto.isHasChangePlan());
        p.setChangePlanDetail(dto.getChangePlanDetail());
        p.setHasRollbackPlan(dto.isHasRollbackPlan());
        p.setRollbackPlanDetail(dto.getRollbackPlanDetail());
        p.setHasBackupPlan(dto.isHasBackupPlan());
        p.setBackupDetail(dto.getBackupDetail());
        p.setOtherDetail(dto.getOtherDetail());
        majorPlanRepository.save(p);

        moveTo(MajorChangeWorkflow.Action.SAVE_PLAN, cr, currentUser,
                ChangeStatus.PLAN_PREPARATION, "บันทึก Change Plan / Roll Back Plan (รอบ " + p.getRound() + ")");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto submitForCabReview(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.SUBMIT_REVIEW, cr, currentUser);

        ImpactAnalyses ia = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId)
                .orElseThrow(() -> new IllegalArgumentException("ยังไม่มีผลวิเคราะห์ผลกระทบ"));
        if (blank(ia.getAffectedSystems()) || blank(ia.getRisks()) || blank(ia.getMitigationMeasures())) {
            throw new IllegalArgumentException("ผลวิเคราะห์ผลกระทบยังไม่ครบ");
        }
        if (assigneeRepository.findByChangeRequestChangeId(changeRequestId).isEmpty()) {
            throw new IllegalArgumentException("ต้องกำหนดผู้รับผิดชอบ (Assignee) อย่างน้อย 1 คนก่อนส่งให้ CAB");
        }
        MajorPlan p = latestPlan(cr);
        if (p == null || (!p.isHasChangePlan() || blank(p.getChangePlanDetail()))) {
            throw new IllegalArgumentException("ต้องมีแผนการดำเนินงาน (Change Plan) ก่อนส่งให้ CAB");
        }
        if (!p.isHasRollbackPlan() || blank(p.getRollbackPlanDetail())) {
            throw new IllegalArgumentException("ต้องมีแผนกู้คืนระบบ (Roll Back Plan) ก่อนส่งให้ CAB");
        }
        if (!attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.MEETING_MINUTES)) {
            throw new IllegalArgumentException("ต้องแนบไฟล์รายงานการประชุม (MEETING_MINUTES) อย่างน้อย 1 ไฟล์");
        }
        if (p.isHasChangePlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.CHANGE_PLAN)) {
            throw new IllegalArgumentException("ติ๊กมี Change Plan แต่ยังไม่แนบไฟล์ CHANGE_PLAN");
        }
        if (p.isHasRollbackPlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.ROLLBACK_PLAN)) {
            throw new IllegalArgumentException("ติ๊กมี Roll Back Plan แต่ยังไม่แนบไฟล์ ROLLBACK_PLAN");
        }

        // reviewedBy = Change Manager ที่ยืนยันก่อนส่ง CAB — ล็อกครั้งแรก ไม่เปลี่ยนภายหลัง
        if (ia.getReviewedBy() == null) {
            ia.setReviewedBy(currentUser);
            ia.setReviewedAt(java.time.LocalDateTime.now());
        }
        impactAnalysisRepository.save(ia);

        moveTo(MajorChangeWorkflow.Action.SUBMIT_REVIEW, cr, currentUser,
                ChangeStatus.CAB_REVIEW, "ส่งแผน (รอบ " + p.getRound() + ") ให้ CAB พิจารณา");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto cabDecision(UUID changeRequestId, MajorDecisionDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.CAB_DECISION, cr, currentUser);
        if (dto.getDecision() == null) {
            throw new IllegalArgumentException("กรุณาระบุมติของ CAB");
        }
        if (dto.getDecision() == ApprovalDecision.REJECTED && blank(dto.getReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลที่ไม่อนุมัติ");
        }

        int round = currentRound(cr);
        Approvals ap = new Approvals();
        ap.setChangeRequest(cr);
        ap.setApprover(currentUser);
        ap.setDecision(dto.getDecision());
        ap.setReason(dto.getReason());
        ap.setRound(round);
        approvalRepository.save(ap);

        if (dto.getDecision() == ApprovalDecision.APPROVED) {
            moveTo(MajorChangeWorkflow.Action.CAB_DECISION, cr, currentUser,
                    ChangeStatus.IMPLEMENTING, "CAB อนุมัติแผน (รอบ " + round + ") — เริ่มดำเนินการเปลี่ยนแปลง");
        } else if (dto.isTerminate()) {
            moveTo(MajorChangeWorkflow.Action.CAB_DECISION, cr, currentUser,
                    ChangeStatus.REJECTED, "CAB ไม่อนุมัติและยุติคำขอ: " + safe(dto.getReason()));
        } else {
            ensurePlanRound(cr, currentUser, round + 1);
            moveTo(MajorChangeWorkflow.Action.CAB_DECISION, cr, currentUser,
                    ChangeStatus.PLAN_PREPARATION, "CAB ไม่อนุมัติ — กลับไปปรับแผน: " + safe(dto.getReason()));
        }
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto recordResult(UUID changeRequestId, MajorResultDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.RECORD_RESULT, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);

        if (dto.getSuccess() == null) {
            throw new IllegalArgumentException("กรุณาระบุผลการดำเนินการ (สำเร็จ/ไม่สำเร็จ)");
        }
        boolean success = dto.getSuccess();
        if (!success && blank(dto.getFailureReason())) {
            throw new IllegalArgumentException("กรุณาระบุสาเหตุที่ดำเนินการไม่สำเร็จ");
        }
        if (dto.getExecutionDate() == null) {
            throw new IllegalArgumentException("กรุณาระบุวันที่ดำเนินการ");
        }

        ExecutionResults er = new ExecutionResults();
        er.setChangeRequest(cr);
        er.setExecutedBy(currentUser);
        er.setSuccess(success);
        er.setFailureReason(dto.getFailureReason());
        er.setRollbackPerformed(dto.getRollbackPerformed() != null && dto.getRollbackPerformed());
        er.setRollbackNotes(dto.getRollbackNotes());
        er.setExecutionDate(dto.getExecutionDate());
        er.setNotes(dto.getNotes());
        er.setRound(currentRound(cr));
        er.setTestByOwnerPerformed(false);
        er.setTestByUserPerformed(false);
        er.setTestSecurityPerformed(false);
        er.setTestByOwnerTestResult(TestResult.NOT_TESTED);
        er.setTestByUserTestResult(TestResult.NOT_TESTED);
        er.setTestSecurityTestResult(TestResult.NOT_TESTED);
        executionResultRepository.save(er);

        if (success) {
            moveTo(MajorChangeWorkflow.Action.RECORD_RESULT, cr, currentUser,
                    ChangeStatus.MONITORING, "ดำเนินการสำเร็จ — เข้าสู่ช่วงเฝ้าระวังผลกระทบ");
        } else if (Boolean.TRUE.equals(dto.getRollbackPerformed())) {
            moveTo(MajorChangeWorkflow.Action.RECORD_RESULT, cr, currentUser,
                    ChangeStatus.ROLLED_BACK, "ดำเนินการไม่สำเร็จ — กู้คืนระบบแล้ว รอปรับแผน");
        } else {
            moveTo(MajorChangeWorkflow.Action.RECORD_RESULT, cr, currentUser,
                    ChangeStatus.CLOSED_FAILED, "ดำเนินการไม่สำเร็จและไม่กู้คืน — ปิดคำร้องไม่สำเร็จ");
        }
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto revisePlan(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.REVISE_PLAN, cr, currentUser);
        ensurePlanRound(cr, currentUser, currentRound(cr) + 1);
        moveTo(MajorChangeWorkflow.Action.REVISE_PLAN, cr, currentUser,
                ChangeStatus.PLAN_PREPARATION, "กลับไปปรับแผน (หลังกู้คืนระบบ)");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto closeAfterMonitoring(UUID changeRequestId, MajorCloseDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.CLOSE_MONITORING, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);

        ExecutionResults er = latestExecution(cr);
        if (er == null) {
            throw new IllegalArgumentException("ต้องมีผลการดำเนินงานก่อนปิดงาน");
        }
        String notes = dto != null && !blank(dto.getNote()) ? dto.getNote() : er.getNotes();
        if (blank(notes)) {
            throw new IllegalArgumentException("กรุณาบันทึกผลการเฝ้าระวัง (notes) ก่อนปิดงาน");
        }
        er.setNotes(notes);
        executionResultRepository.save(er);

        moveTo(MajorChangeWorkflow.Action.CLOSE_MONITORING, cr, currentUser,
                ChangeStatus.AWAITING_CAB_ACK, "เฝ้าระวังแล้วไม่พบผลกระทบ — ส่ง CAB ลงนามรับทราบผล");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto cabAcknowledge(UUID changeRequestId, MajorCloseDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        requireAction(MajorChangeWorkflow.Action.CAB_ACK, cr, currentUser);

        ExecutionResults er = latestExecution(cr);
        if (er == null) {
            throw new IllegalArgumentException("ต้องมีผลการดำเนินงานก่อนให้ CAB ลงนามรับทราบ");
        }
        if (blank(er.getNotes())) {
            throw new IllegalArgumentException("ต้องมีบันทึกผลการดำเนินงาน (notes) ก่อนปิดสำเร็จ");
        }
        boolean anyTest = Boolean.TRUE.equals(er.getTestByOwnerPerformed())
                || Boolean.TRUE.equals(er.getTestByUserPerformed())
                || Boolean.TRUE.equals(er.getTestSecurityPerformed());
        if (anyTest
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.TEST_RESULT)) {
            throw new IllegalArgumentException("มีการทดสอบแต่ยังไม่แนบไฟล์ผลการทดสอบ (TEST_RESULT)");
        }
        // ไม่มี EXECUTION_RESULT → เตือนเท่านั้น ไม่ปฏิเสธ (log แล้วไปต่อ)

        Approvals ap = new Approvals();
        ap.setChangeRequest(cr);
        ap.setApprover(currentUser);
        ap.setDecision(ApprovalDecision.APPROVED);
        ap.setReason(dto != null ? dto.getAckNote() : null);
        ap.setRound(currentRound(cr));
        approvalRepository.save(ap);

        moveTo(MajorChangeWorkflow.Action.CAB_ACK, cr, currentUser,
                ChangeStatus.CLOSED_SUCCESS, "CAB ลงนามรับทราบผลการเปลี่ยนแปลง — ปิดคำร้องสำเร็จ");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto cancel(UUID changeRequestId, MajorCancelDto dto, User currentUser) {
        ChangeRequest cr = requireMajor(changeRequestId, currentUser);
        if (!workflow.roleAllowed(MajorChangeWorkflow.Action.CANCEL, currentUser)) {
            throw new AccessDeniedException("ไม่มีสิทธิ์ยกเลิกคำร้อง Major");
        }
        if (!workflow.canFrom(MajorChangeWorkflow.Action.CANCEL, cr.getStatus())) {
            throw new IllegalStateException("ยกเลิกได้เฉพาะก่อนเข้าขั้นดำเนินการ (IMPLEMENTING) เท่านั้น");
        }
        boolean isRequester = cr.getRequester() != null && currentUser != null
                && cr.getRequester().getId().equals(currentUser.getId());
        boolean isCm = currentUser != null && currentUser.getRoles() != null
                && currentUser.getRoles().stream().anyMatch(r -> r.getRole() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role.CHANGE_MANAGER);
        if (!isRequester && !isCm) {
            throw new AccessDeniedException("เฉพาะผู้ร้องขอหรือ Change Manager เท่านั้นที่ยกเลิกได้");
        }
        if (dto == null || blank(dto.getReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลการยกเลิก");
        }
        moveTo(MajorChangeWorkflow.Action.CANCEL, cr, currentUser,
                ChangeStatus.CANCELLED, "ยกเลิกคำร้อง Major: " + dto.getReason());
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
