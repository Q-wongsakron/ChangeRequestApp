package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.EmergencyChangeService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.services.Impl.workflow.EmergencyChangeWorkflow;
import com.wongsakronDBD.ChangeRequest.util.WorkingDayCalculator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrator ของ Emergency Change (ISMS 2569-V1.0)
 * กฎ transition/สิทธิ์อ้างจาก {@link EmergencyChangeWorkflow} เท่านั้น
 */
@Service
public class EmergencyChangeServiceImpl implements EmergencyChangeService {

    private final ChangeRequestRepository changeRequestRepository;
    private final EmergencyPlanRepository planRepository;
    private final ChangeRequestAssigneeRepository assigneeRepository;
    private final ApprovalRepository approvalRepository;
    private final ExecutionResultRepository executionResultRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;
    private final StatusHistoryService statusHistoryService;
    private final EmergencyChangeWorkflow workflow;
    private final ChangeRequestService changeRequestService;
    private final WorkingDayCalculator workingDays;

    @Value("${app.emergency.target-hours:12}")
    private int targetHours = 12;
    @Value("${app.emergency.backfill-business-days:3}")
    private int backfillBusinessDays = 3;
    @Value("${app.emergency.monitoring-business-days:3}")
    private int monitoringBusinessDays = 3;

    public EmergencyChangeServiceImpl(ChangeRequestRepository changeRequestRepository,
                                      EmergencyPlanRepository planRepository,
                                      ChangeRequestAssigneeRepository assigneeRepository,
                                      ApprovalRepository approvalRepository,
                                      ExecutionResultRepository executionResultRepository,
                                      AttachmentRepository attachmentRepository,
                                      UserRepository userRepository,
                                      StatusHistoryService statusHistoryService,
                                      EmergencyChangeWorkflow workflow,
                                      ChangeRequestService changeRequestService,
                                      WorkingDayCalculator workingDays) {
        this.changeRequestRepository = changeRequestRepository;
        this.planRepository = planRepository;
        this.assigneeRepository = assigneeRepository;
        this.approvalRepository = approvalRepository;
        this.executionResultRepository = executionResultRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
        this.statusHistoryService = statusHistoryService;
        this.workflow = workflow;
        this.changeRequestService = changeRequestService;
        this.workingDays = workingDays;
    }

    /* ============================ guards ============================ */

    private ChangeRequest requireEmergency(UUID id, User user) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!workflow.applies(cr)) {
            throw new IllegalStateException("คำร้องนี้ไม่ใช่ประเภท Emergency");
        }
        if (!changeRequestService.canView(id, user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงคำร้องนี้");
        }
        return cr;
    }

    private void requireAction(EmergencyChangeWorkflow.Action action, ChangeRequest cr, User user) {
        if (hasRole(user, Role.ADMIN)) {
            return; // ADMIN ทำได้ทุกขั้น (superuser)
        }
        if (!workflow.roleAllowed(action, user)) {
            throw new AccessDeniedException("บทบาทของคุณไม่มีสิทธิ์ดำเนินการขั้นนี้ (" + action + ")");
        }
        if (!workflow.canFrom(action, cr.getStatus())) {
            throw new IllegalStateException("คำร้องไม่ได้อยู่ในขั้นที่ดำเนินการนี้ได้ (สถานะปัจจุบัน: " + cr.getStatus() + ")");
        }
    }

    private void requireAssignedAssignee(ChangeRequest cr, User user) {
        if (hasRole(user, Role.ADMIN)) {
            return; // ADMIN ทำได้ทุกขั้น
        }
        boolean ok = assigneeRepository.findByChangeRequestChangeId(cr.getChangeId()).stream()
                .anyMatch(a -> a.getUser() != null && user != null && a.getUser().getId().equals(user.getId()));
        if (!ok) {
            throw new AccessDeniedException("เฉพาะผู้รับผิดชอบ (Assignee) ที่ถูกมอบหมายของคำร้องนี้เท่านั้น");
        }
    }

    private static boolean hasRole(User u, Role r) {
        return u != null && u.getRoles() != null && u.getRoles().stream().anyMatch(ur -> ur.getRole() == r);
    }

    private void moveTo(EmergencyChangeWorkflow.Action action, ChangeRequest cr, User user, ChangeStatus to, String note) {
        moveTo(action, cr, user, to, note, false);
    }

    private void moveTo(EmergencyChangeWorkflow.Action action, ChangeRequest cr, User user, ChangeStatus to, String note,
                        boolean notifyOnSameStatus) {
        if (!hasRole(user, Role.ADMIN) && !workflow.canTransition(action, cr.getStatus(), to)) {
            throw new IllegalStateException("transition นี้ไม่อยู่ในตารางของ Emergency: " + cr.getStatus() + " → " + to);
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

    private int currentRound(ChangeRequest cr) {
        return planRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(cr.getChangeId())
                .map(EmergencyPlan::getRound).orElse(1);
    }

    private EmergencyPlan latestPlan(ChangeRequest cr) {
        return planRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(cr.getChangeId()).orElse(null);
    }

    private void ensureRound(ChangeRequest cr, User user, int round) {
        boolean exists = planRepository.findByChangeRequestChangeIdOrderByRoundAsc(cr.getChangeId()).stream()
                .anyMatch(p -> p.getRound() == round);
        if (!exists) {
            EmergencyPlan p = new EmergencyPlan();
            p.setChangeRequest(cr);
            p.setRound(round);
            p.setCreatedBy(user);
            planRepository.save(p);
        }
    }

    private ExecutionResults latestExecution(ChangeRequest cr) {
        List<ExecutionResults> list = executionResultRepository.findByChangeRequestChangeId(cr.getChangeId());
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    private Approvals latestApproval(ChangeRequest cr) {
        List<Approvals> list = approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(cr.getChangeId());
        return list.isEmpty() ? null : list.get(list.size() - 1);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    /* ============================ actions ============================ */

    @Override
    @Transactional(readOnly = true)
    public EmergencyStateDto getState(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        EmergencyStateDto s = new EmergencyStateDto();
        s.setChangeType(cr.getChangeType() != null ? cr.getChangeType().name() : null);
        s.setStatus(cr.getStatus() != null ? cr.getStatus().name() : null);
        s.setRound(currentRound(cr));
        s.setSubmittedAt(cr.getSubmittedAt());
        s.setImplementationStartedAt(cr.getImplementationStartedAt());
        s.setBackfillDueAt(cr.getBackfillDueAt());
        s.setEmergencyDeclaredByName(cr.getEmergencyDeclaredBy() != null ? cr.getEmergencyDeclaredBy().getFullName() : null);
        s.setEmergencyDeclaredAt(cr.getEmergencyDeclaredAt());

        LocalDateTime now = LocalDateTime.now();
        if (cr.getSubmittedAt() != null) {
            LocalDateTime targetAt = cr.getSubmittedAt().plusHours(targetHours);
            s.setTargetAt(targetAt);
            boolean closed = cr.getStatus() == ChangeStatus.CLOSED_SUCCESS || cr.getStatus() == ChangeStatus.CANCELLED;
            s.setTargetOverdue(!closed && now.isAfter(targetAt));
        }
        s.setBackfillOverdue(cr.getBackfillDueAt() != null && now.isAfter(cr.getBackfillDueAt()));

        ExecutionResults exec = latestExecution(cr);
        if (exec != null && exec.getExecutionDate() != null) {
            s.setEarliestCloseDate(workingDays.plusBusinessDays(exec.getExecutionDate(), monitoringBusinessDays));
        }

        for (ChangeRequestAssignee a : assigneeRepository.findByChangeRequestChangeId(changeRequestId)) {
            EmergencyStateDto.Assignee d = new EmergencyStateDto.Assignee();
            d.setUserId(a.getUser() != null ? a.getUser().getId().toString() : null);
            d.setFullName(a.getUser() != null ? a.getUser().getFullName() : null);
            d.setDuty(a.getDuty());
            s.getAssignees().add(d);
        }

        EmergencyPlan p = latestPlan(cr);
        if (p != null) {
            s.setAffectedSystems(p.getAffectedSystems());
            s.setRisks(p.getRisks());
            s.setMitigationMeasures(p.getMitigationMeasures());
            s.setChangePlanDetail(p.getChangePlanDetail());
            s.setHasChangePlan(p.isHasChangePlan());
            s.setRollbackPlanDetail(p.getRollbackPlanDetail());
            s.setHasRollbackPlan(p.isHasRollbackPlan());
        }

        Approvals ap = latestApproval(cr);
        if (ap != null) {
            s.setApprovalDecision(ap.getDecision() != null ? ap.getDecision().name() : null);
            s.setApprovalReason(ap.getReason());
            s.setApprovalByName(ap.getApprover() != null ? ap.getApprover().getFullName() : null);
            s.setApprovalAt(ap.getDecidedAt());
            s.setApprovalRetroactive(ap.getRetroactive());
        }

        if (exec != null) {
            s.setExecutionSuccess(Boolean.TRUE.equals(exec.getSuccess()));
            s.setExecutionFailureReason(exec.getFailureReason());
            s.setExecutionNotes(exec.getNotes());
            s.setExecutionDate(exec.getExecutionDate());
        }

        s.setSoReviewByName(cr.getSoReviewBy() != null ? cr.getSoReviewBy().getFullName() : null);
        s.setSoReviewAt(cr.getSoReviewAt());
        s.setSoReviewNote(cr.getSoReviewNote());
        s.setCmReportByName(cr.getCmReportBy() != null ? cr.getCmReportBy().getFullName() : null);
        s.setCmReportAt(cr.getCmReportAt());
        s.setRequesterNotifiedAt(cr.getRequesterNotifiedAt());
        return s;
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto declare(UUID changeRequestId, EmergencyDeclareDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.DECLARE, cr, currentUser);
        if (dto.getAssignees() == null || dto.getAssignees().isEmpty()) {
            throw new IllegalArgumentException("กรุณากำหนดผู้รับผิดชอบ (Assignee) อย่างน้อย 1 คน");
        }
        assigneeRepository.deleteAll(assigneeRepository.findByChangeRequestChangeId(changeRequestId));
        for (EmergencyDeclareDto.Assignee a : dto.getAssignees()) {
            if (a.getUserId() == null) {
                continue;
            }
            User au = userRepository.findById(a.getUserId())
                    .orElseThrow(() -> new IllegalArgumentException("ไม่พบผู้ใช้ Assignee: " + a.getUserId()));
            ChangeRequestAssignee e = new ChangeRequestAssignee();
            e.setChangeRequest(cr);
            e.setUser(au);
            e.setDuty(a.getDuty());
            e.setAssignedBy(currentUser.getUsername());
            assigneeRepository.save(e);
        }
        cr.setEmergencyDeclaredBy(currentUser);
        cr.setEmergencyDeclaredAt(LocalDateTime.now());
        changeRequestRepository.save(cr);

        String note = "จัดประเภท Emergency + กำหนดผู้รับผิดชอบ";
        if (blank(cr.getIncidentId())) {
            note += " (แนะนำให้ระบุ Incident ID)";
        }
        moveTo(EmergencyChangeWorkflow.Action.DECLARE, cr, currentUser, ChangeStatus.EMERGENCY_ASSIGNED,
                note + (blank(dto.getNote()) ? "" : " — " + dto.getNote()), true);
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto startPlan(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.START_PLAN, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);
        ensureRound(cr, currentUser, 1);
        moveTo(EmergencyChangeWorkflow.Action.START_PLAN, cr, currentUser, ChangeStatus.PLAN_PREPARATION,
                "เลือกเส้นทางทำแผนก่อนดำเนินการ");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto startImplement(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.START_IMPLEMENT, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);
        LocalDateTime now = LocalDateTime.now();
        cr.setImplementationStartedAt(now);
        cr.setBackfillDueAt(workingDays.plusBusinessDays(now, backfillBusinessDays));
        changeRequestRepository.save(cr);
        moveTo(EmergencyChangeWorkflow.Action.START_IMPLEMENT, cr, currentUser, ChangeStatus.IMPLEMENTING,
                "เลือกเส้นทางลัด: เริ่มดำเนินการก่อน แล้วบันทึกผลกระทบ/แผนย้อนหลัง");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto savePlan(UUID changeRequestId, EmergencyPlanDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.SAVE_PLAN, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);

        EmergencyPlan p = latestPlan(cr);
        if (p == null) {
            ensureRound(cr, currentUser, 1);
            p = latestPlan(cr);
        }
        p.setAffectedSystems(dto.getAffectedSystems());
        p.setRisks(dto.getRisks());
        p.setMitigationMeasures(dto.getMitigationMeasures());
        p.setChangePlanDetail(dto.getChangePlanDetail());
        p.setHasChangePlan(dto.isHasChangePlan());
        p.setRollbackPlanDetail(dto.getRollbackPlanDetail());
        p.setHasRollbackPlan(dto.isHasRollbackPlan());
        planRepository.save(p);

        String note = "บันทึกผลกระทบ/แผน (รอบ " + p.getRound() + ")";
        if (cr.getImplementationStartedAt() != null && cr.getBackfillDueAt() != null
                && LocalDateTime.now().isAfter(cr.getBackfillDueAt())) {
            note += " — overdue (เกินกำหนด " + cr.getBackfillDueAt().toLocalDate() + ")";
        }
        moveTo(EmergencyChangeWorkflow.Action.SAVE_PLAN, cr, currentUser, cr.getStatus(), note);
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto beginImplement(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.BEGIN_IMPLEMENT, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);
        LocalDateTime now = LocalDateTime.now();
        if (cr.getImplementationStartedAt() == null) {
            cr.setImplementationStartedAt(now);
            cr.setBackfillDueAt(workingDays.plusBusinessDays(now, backfillBusinessDays));
            changeRequestRepository.save(cr);
        }
        moveTo(EmergencyChangeWorkflow.Action.BEGIN_IMPLEMENT, cr, currentUser, ChangeStatus.IMPLEMENTING,
                "เริ่มดำเนินการเปลี่ยนแปลงจากขั้นทำแผน");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto recordResult(UUID changeRequestId, EmergencyResultDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.RECORD_RESULT, cr, currentUser);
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
        er.setRollbackPerformed(Boolean.TRUE.equals(dto.getRollbackPerformed()));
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
            moveTo(EmergencyChangeWorkflow.Action.RECORD_RESULT, cr, currentUser, ChangeStatus.MONITORING,
                    "ดำเนินการสำเร็จ — เข้าสู่ช่วงเฝ้าระวังผลกระทบ");
        } else {
            // บันทึกผล "ไม่สำเร็จ" → ปิดคำร้องเป็นไม่สำเร็จ → ไปขั้นลงนามรับทราบ (Service Owner)
            String rb = Boolean.TRUE.equals(dto.getRollbackPerformed()) ? " (กู้คืนระบบเรียบร้อย)" : "";
            moveTo(EmergencyChangeWorkflow.Action.RECORD_RESULT, cr, currentUser, ChangeStatus.CLOSED_FAILED,
                    "ดำเนินการไม่สำเร็จ" + rb + " — ปิดคำร้องไม่สำเร็จ");
        }
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto revisePlan(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.REVISE_PLAN, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);
        ensureRound(cr, currentUser, currentRound(cr) + 1);
        moveTo(EmergencyChangeWorkflow.Action.REVISE_PLAN, cr, currentUser, ChangeStatus.PLAN_PREPARATION,
                "กู้คืนแล้ว — กำหนดแผนใหม่");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto closeMonitoring(UUID changeRequestId, EmergencyReviewDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.CLOSE_MONITORING, cr, currentUser);
        requireAssignedAssignee(cr, currentUser);

        ExecutionResults er = latestExecution(cr);
        if (er == null) {
            throw new IllegalArgumentException("ต้องมีผลการดำเนินงานก่อนปิดงาน");
        }
        EmergencyPlan p = latestPlan(cr);
        if (p == null || blank(p.getAffectedSystems()) || blank(p.getRisks()) || blank(p.getMitigationMeasures())) {
            throw new IllegalArgumentException("ต้องกรอกผลวิเคราะห์ผลกระทบ (ระบบที่เกี่ยวข้อง/ภาวะเสี่ยง/มาตรการ) ให้ครบก่อนปิดงาน");
        }
        if (cr.getImpactLevel() == null) {
            throw new IllegalArgumentException("ยังไม่ได้กำหนดระดับผลกระทบ (impactLevel)");
        }
        if (p.isHasChangePlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.CHANGE_PLAN)) {
            throw new IllegalArgumentException("ติ๊กมี Change Plan แต่ยังไม่แนบไฟล์ CHANGE_PLAN");
        }
        if (p.isHasRollbackPlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.ROLLBACK_PLAN)) {
            throw new IllegalArgumentException("ติ๊กมี Roll Back Plan แต่ยังไม่แนบไฟล์ ROLLBACK_PLAN");
        }
        String notes = dto != null && !blank(dto.getNote()) ? dto.getNote() : er.getNotes();
        if (blank(notes)) {
            throw new IllegalArgumentException("กรุณาบันทึกผลการเฝ้าระวัง (notes) ก่อนปิดงาน");
        }
        er.setNotes(notes);
        executionResultRepository.save(er);

        boolean anyTest = Boolean.TRUE.equals(er.getTestByOwnerPerformed())
                || Boolean.TRUE.equals(er.getTestByUserPerformed())
                || Boolean.TRUE.equals(er.getTestSecurityPerformed());
        if (anyTest
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.TEST_RESULT)) {
            throw new IllegalArgumentException("มีการทดสอบแต่ยังไม่แนบไฟล์ผลการทดสอบ (TEST_RESULT)");
        }

        // เงื่อนไข 3 วันทำการ
        if (er.getExecutionDate() != null) {
            LocalDate earliest = workingDays.plusBusinessDays(er.getExecutionDate(), monitoringBusinessDays);
            if (LocalDate.now().isBefore(earliest)) {
                throw new IllegalArgumentException("ยังปิดไม่ได้ — ปิดได้เร็วที่สุดวันที่ " + earliest
                        + " (เฝ้าระวังขั้นต่ำ " + monitoringBusinessDays + " วันทำการ)");
            }
        }

        moveTo(EmergencyChangeWorkflow.Action.CLOSE_MONITORING, cr, currentUser, ChangeStatus.AWAITING_ACK,
                "เฝ้าระวังแล้วไม่พบผลกระทบ — รอ Service Owner ลงนามรับทราบ");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto approve(UUID changeRequestId, EmergencyApproveDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        if (!hasRole(currentUser, Role.SERVICE_OWNER)) {
            throw new AccessDeniedException("เฉพาะ Service Owner เท่านั้นที่พิจารณาอนุมัติได้");
        }
        if (dto.getDecision() == null) {
            throw new IllegalArgumentException("กรุณาระบุมติ (อนุมัติ/ไม่อนุมัติ)");
        }
        if (cr.getStatus() == ChangeStatus.CLOSED_SUCCESS || cr.getStatus() == ChangeStatus.CANCELLED
                || cr.getStatus() == ChangeStatus.REJECTED) {
            throw new IllegalStateException("คำร้องสิ้นสุดแล้ว ไม่สามารถพิจารณาได้");
        }
        LocalDateTime decidedAt = LocalDateTime.now();
        boolean retrospective = cr.getImplementationStartedAt() != null
                && decidedAt.isAfter(cr.getImplementationStartedAt());
        boolean approve = dto.getDecision() == ApprovalDecision.APPROVED;

        if (approve && retrospective
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.APPROVAL_LETTER)) {
            throw new IllegalArgumentException("อนุมัติย้อนหลังต้องแนบหนังสืออนุมัติ (APPROVAL_LETTER) อย่างน้อย 1 ไฟล์");
        }
        if (!approve && blank(dto.getReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลที่ไม่อนุมัติ");
        }

        Approvals ap = new Approvals();
        ap.setChangeRequest(cr);
        ap.setApprover(currentUser);
        ap.setDecision(dto.getDecision());
        ap.setReason(dto.getReason());
        ap.setRound(currentRound(cr));
        ap.setRetroactive(retrospective);
        approvalRepository.save(ap);

        boolean beforeImplementing = cr.getStatus() == ChangeStatus.EMERGENCY_ASSIGNED
                || cr.getStatus() == ChangeStatus.PLAN_PREPARATION;
        if (!approve && beforeImplementing) {
            // เหมือน Minor: ไม่อนุมัติก่อนเริ่มดำเนินการ → REJECTED
            ChangeStatus from = cr.getStatus();
            cr.setStatus(ChangeStatus.REJECTED);
            changeRequestRepository.save(cr);
            statusHistoryService.record(cr, from, ChangeStatus.REJECTED, currentUser,
                    "Service Owner ไม่อนุมัติ: " + dto.getReason());
        } else if (!approve) {
            statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser,
                    "Service Owner ไม่อนุมัติหลังเริ่มดำเนินการ — ห้ามปิดสำเร็จ: " + dto.getReason());
        } else {
            statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser,
                    "Service Owner อนุมัติ" + (retrospective ? " (ย้อนหลัง)" : ""));
        }
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto logImpact(UUID changeRequestId, EmergencyReviewDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        if (cr.getStatus() != ChangeStatus.MONITORING) {
            throw new IllegalStateException("บันทึกผลกระทบระหว่างเฝ้าระวังได้เฉพาะสถานะ MONITORING");
        }
        requireAssignedAssignee(cr, currentUser);
        if (dto == null || blank(dto.getNote())) {
            throw new IllegalArgumentException("กรุณาระบุผลกระทบที่พบ");
        }
        statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser,
                "พบผลกระทบระหว่างเฝ้าระวัง: " + dto.getNote());
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto svAcknowledge(UUID changeRequestId, EmergencyReviewDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.SV_ACK, cr, currentUser);

        Approvals ap = latestApproval(cr);
        if (ap == null || ap.getDecision() != ApprovalDecision.APPROVED) {
            throw new IllegalStateException("ต้องได้รับการอนุมัติจาก Service Owner ก่อนปิดสำเร็จ");
        }
        if (Boolean.TRUE.equals(ap.getRetroactive())
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.APPROVAL_LETTER)) {
            throw new IllegalArgumentException("การอนุมัติย้อนหลังต้องมีหนังสืออนุมัติ (APPROVAL_LETTER)");
        }
        moveTo(EmergencyChangeWorkflow.Action.SV_ACK, cr, currentUser, ChangeStatus.CLOSED_SUCCESS,
                "Service Owner ลงนามรับทราบผล — ปิดคำร้องสำเร็จ");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto soReview(UUID changeRequestId, EmergencyReviewDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        if (cr.getStatus() != ChangeStatus.CLOSED_SUCCESS) {
            throw new IllegalStateException("งานตรวจสอบทำได้หลังปิดสำเร็จเท่านั้น");
        }
        if (!hasRole(currentUser, Role.SYSTEM_OWNER)) {
            throw new AccessDeniedException("งานนี้เป็นของ System Owner");
        }
        // ล็อกการลงนามตรวจสอบของ System Owner: ตั้งครั้งแรกเท่านั้น
        if (cr.getSoReviewBy() == null) {
            cr.setSoReviewBy(currentUser);
            cr.setSoReviewAt(LocalDateTime.now());
            cr.setSoReviewNote(dto != null ? dto.getNote() : null);
        }
        changeRequestRepository.save(cr);
        statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser, "System Owner ตรวจสอบการเปลี่ยนแปลง");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto cmReport(UUID changeRequestId, EmergencyReviewDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        if (cr.getStatus() != ChangeStatus.CLOSED_SUCCESS) {
            throw new IllegalStateException("งานรายงานทำได้หลังปิดสำเร็จเท่านั้น");
        }
        if (!hasRole(currentUser, Role.CHANGE_MANAGER)) {
            throw new AccessDeniedException("งานนี้เป็นของ Change Manager");
        }
        // ล็อกการลงนามรายงานของ Change Manager: ตั้งครั้งแรกเท่านั้น
        if (cr.getCmReportBy() == null) {
            cr.setCmReportBy(currentUser);
            cr.setCmReportAt(LocalDateTime.now());
        }
        if (dto != null && dto.isRequesterNotified() && cr.getRequesterNotifiedAt() == null) {
            cr.setRequesterNotifiedAt(LocalDateTime.now());
        }
        changeRequestRepository.save(cr);
        statusHistoryService.record(cr, cr.getStatus(), cr.getStatus(), currentUser, "Change Manager ตรวจสอบผลและรายงาน Service Owner");
        return changeRequestService.getById(changeRequestId, currentUser);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto cancel(UUID changeRequestId, EmergencyCancelDto dto, User currentUser) {
        ChangeRequest cr = requireEmergency(changeRequestId, currentUser);
        requireAction(EmergencyChangeWorkflow.Action.CANCEL, cr, currentUser);
        boolean isRequester = cr.getRequester() != null && currentUser != null
                && cr.getRequester().getId().equals(currentUser.getId());
        if (!isRequester) {
            throw new AccessDeniedException("เฉพาะผู้ร้องขอเท่านั้นที่ยกเลิกได้");
        }
        if (dto == null || blank(dto.getReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลการยกเลิก");
        }
        moveTo(EmergencyChangeWorkflow.Action.CANCEL, cr, currentUser, ChangeStatus.CANCELLED,
                "ยกเลิกคำร้อง Emergency: " + dto.getReason());
        return changeRequestService.getById(changeRequestId, currentUser);
    }
}
