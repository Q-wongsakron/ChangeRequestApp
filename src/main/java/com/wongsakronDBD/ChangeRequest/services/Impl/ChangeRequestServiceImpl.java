package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.ApprovalMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ChangeRequestMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ExecutionResultMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ImpactAnalysisMapper;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ChangeRequestServiceImpl implements ChangeRequestService {

    private final ChangeRequestRepository changeRequestRepository;
    private final StatusHistoryService statusHistoryService;
    private final ChangeRequestMapper changeRequestMapper;
    private final SystemsOwnRepository systemsOwnRepository;
    private final ImpactAnalysisRepository impactAnalysisRepository;
    private final ImpactAnalysisMapper impactAnalysisMapper;
    private final UserRepository userRepository;
    private final ApprovalRepository approvalRepository;
    private final ApprovalMapper approvalMapper;
    private final ChangeRequestAssigneeRepository changeRequestAssigneeRepository;
    private final ExecutionResultRepository executionResultRepository;
    private final ExecutionResultMapper executionResultMapper;

    private static final long MIN_MONITORING_BUSINESS_DAYS = 3;
    private final StatusHistoryRepository statusHistoryRepository;

    public ChangeRequestServiceImpl(ChangeRequestRepository changeRequestRepository, StatusHistoryService statusHistoryService, ChangeRequestMapper changeRequestMapper, SystemsOwnRepository systemsOwnRepository, ImpactAnalysisRepository impactAnalysisRepository, ImpactAnalysisMapper impactAnalysisMapper, UserRepository userRepository, ApprovalRepository approvalRepository, ApprovalMapper approvalMapper, ChangeRequestAssigneeRepository changeRequestAssigneeRepository, ExecutionResultRepository executionResultRepository, ExecutionResultMapper executionResultMapper, StatusHistoryRepository statusHistoryRepository) {
        this.changeRequestRepository = changeRequestRepository;
        this.statusHistoryService = statusHistoryService;
        this.changeRequestMapper = changeRequestMapper;
        this.systemsOwnRepository = systemsOwnRepository;
        this.impactAnalysisRepository = impactAnalysisRepository;
        this.impactAnalysisMapper = impactAnalysisMapper;
        this.userRepository = userRepository;
        this.approvalRepository = approvalRepository;
        this.approvalMapper = approvalMapper;
        this.changeRequestAssigneeRepository = changeRequestAssigneeRepository;
        this.executionResultRepository = executionResultRepository;
        this.executionResultMapper = executionResultMapper;
        this.statusHistoryRepository = statusHistoryRepository;
    }

    @Override
    public ChangeRequestResponseDto createDraft(ChangeRequestCreateDto dto, User currentUser) {

        ChangeRequest cr  = new ChangeRequest();
        cr.setRequester(currentUser);
        cr.setChangeDetails(dto.getChangeDetails());
        cr.setUrgencyLevel(dto.getUrgency());
        cr.setStatus(ChangeStatus.DRAFT);

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, null, ChangeStatus.DRAFT, currentUser, "สร้างคำร้อง");

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto getById(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }
        return changeRequestMapper.toDto(cr);
    }

    @Override
    public ChangeRequestResponseDto update(UUID id, ChangeRequestUpdateDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));

        boolean isOwner = cr.getRequester().getId().equals(currentUser.getId());
        boolean isSystemOwner = currentUser.getRoles().stream().anyMatch(r -> r.getRole() == Role.SYSTEM_OWNER);

        if (!isOwner && !isSystemOwner) { throw new IllegalStateException("คุณไม่มีสิทธิ์แก้ไขคำร้องนี้"); }

        if (cr.getStatus() != ChangeStatus.DRAFT) {
            throw new IllegalStateException("แก้ไขได้เฉพาะคำร้องที่ยังเป็นร่างเท่านั้น");
        }

        if(dto.getChangeDetails() != null) cr.setChangeDetails(dto.getChangeDetails());
        if(dto.getUrgency() != null) cr.setUrgencyLevel(dto.getUrgency());
        if(dto.getSystemId() != null){
            SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId()).orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));
            cr.setSystem(system);
        }

        if(dto.getExpectedCompletionDate() != null) cr.setExpectedCompletionData(dto.getExpectedCompletionDate());

        ChangeRequest saved = changeRequestRepository.save(cr);

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto submit(UUID id, ChangeRequestSubmitDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId()).orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        if(!cr.getRequester().getId().equals(currentUser.getId())){
            throw new IllegalStateException("คุณไม่มีสิทธิ์ในคำร้องนี้");
        }

        cr.setChangeDetails(dto.getChangeDetails());
        cr.setUrgencyLevel(dto.getUrgency());
        cr.setSystem(system);

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.SUBMITTED);
        cr.setSubmittedAt(LocalDateTime.now());

        cr.setChangeCode(generateChangeCode());

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.SUBMITTED, currentUser, "ผู้ร้องขอยืนยันส่งคำร้อง");

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto classify(UUID id, ChangeRequestClassifyDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if(cr.getStatus() != ChangeStatus.SUBMITTED){
            throw new IllegalStateException("คำร้องนี้ต้องถูกส่งก่อนจึงจะจัดประเภทได้");
        }

        cr.setImpactLevel(dto.getImpactLevel());
        cr.setChangeType(dto.getChangeType());

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.SCREENING);

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.SCREENING, currentUser,
                "กำหนดระดับผลกระทบและประเภทการเปลี่ยนแปลง");
        return changeRequestMapper.toDto(saved);
    }

    @Override
    public List<ChangeRequestResponseDto> getByRequester(User requester) {
        return changeRequestRepository.findByRequester(requester).stream()
                .map(changeRequestMapper::toDto)
                .toList();
    }

    @Override
    public List<ChangeRequestResponseDto> getMyTasks(User currentUser) {
        List<Role> roles = currentUser.getRoles().stream()
                .map(UserRole::getRole)
                .toList();

        List<ChangeRequest> result = new ArrayList<>();
        if (roles.contains(Role.SYSTEM_OWNER)){
            result.addAll(changeRequestRepository.findByStatus(ChangeStatus.SUBMITTED));
        }

        if (roles.contains(Role.SERVICE_OWNER)){
            result.addAll(changeRequestRepository.findByStatus(ChangeStatus.SCREENING));
            // check status again
            result.addAll(changeRequestRepository.findByStatus(ChangeStatus.APPROVED));
        }

        if (roles.contains(Role.ASSIGNEE)){
            result.addAll(changeRequestRepository.findByRequester(currentUser));
        }

        return result.stream().distinct().map(changeRequestMapper::toDto).toList();




    }

    @Override
    public ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(()-> new RuntimeException("ไม่พบคำร้องนี้"));

        if(cr.getStatus() != ChangeStatus.SCREENING){
            throw new IllegalStateException("คำร้องนี้ต้องถูกจัดประเภทก่อนจึงจะวิเคราะห์ผลกระทบได้");
        }

        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).orElse(new ImpactAnalyses());

        impact.setAffectedSystems(dto.getAffectSystems());
        impact.setRisks(dto.getRisks());
        impact.setMitigationMeasures(dto.getMitigationMeasures());
        impact.setHasBackupPlan(dto.getHasBackupPlan());
        impact.setHasChangePlan(dto.getHasChangePlan());
        impact.setHasRollbackPlan(dto.getHasRollBackPlan());
        impact.setChangePlanDetail(dto.getChanePlanDetail());
        impact.setAnalyzedBy(currentUser);

        ImpactAnalyses saved = impactAnalysisRepository.save(impact);
        return impactAnalysisMapper.toDto(saved);
    }

    @Override
    public ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId) {
        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).orElseThrow(()-> new RuntimeException("ยังไม่มีการวิเคราหะ์ผลกระทบสำหรับคำร้องนี้"));
        return impactAnalysisMapper.toDto(impact);
    }

    @Override
    public ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));

        if(cr.getStatus() != ChangeStatus.SCREENING){
            throw new IllegalArgumentException("คำร้องนี้ต้องจัดประเภทก่อนจึงจะมอบหมายผู้รับผิดชอบได้");
        }

        for(UUID assigneeId : dto.getAssigneeId()){
            User assignee = userRepository.findById(assigneeId)
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
            boolean hasAssigneeRole  = assignee.getRoles().stream().anyMatch(r -> r.getRole() == Role.ASSIGNEE);
            if(!hasAssigneeRole){
                throw new IllegalStateException("ผู้ใชงาน" + assignee.getFullName() + " ไม่มีสิทธิ์ ASSIGNEE");
            }

            ChangeRequestAssignee link = new ChangeRequestAssignee();
            link.setChangeRequest(cr);
            link.setAssignedBy(currentUser.getFullName());
            link.setUser(assignee);
            changeRequestAssigneeRepository.save(link);
        }

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.PENDING_APPROVAL);

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.PENDING_APPROVAL, currentUser, "มอบหมายงานให้" + dto.getAssigneeId().size() + " คน");
        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ApprovalResponseDto decide(UUID id, ApprovalDecisionDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        if(cr.getStatus() != ChangeStatus.PENDING_APPROVAL){
            throw new IllegalStateException("คำร้องนี้ต้องมอบหมายผู้รับผิดชอบก่อน");
        }

        if ( dto.getDecision() == ApprovalDecision.REJECTED &&
                (dto.getReason() == null || dto.getReason().isBlank())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลในการไม่อนุมัติ");
        }

        Approvals approval = new Approvals();
        approval.setChangeRequest(cr);
        approval.setApprover(currentUser);
        approval.setDecision(dto.getDecision());
        approval.setReason(dto.getReason());
        Approvals savedApproval = approvalRepository.save(approval);

        ChangeStatus oldStatus = cr.getStatus();
        ChangeStatus newStatus = (dto.getDecision() == ApprovalDecision.APPROVED)
                ? ChangeStatus.APPROVED
                : ChangeStatus.REJECTED;
        cr.setStatus(newStatus);
        changeRequestRepository.save(cr);

        String note = (dto.getDecision() == ApprovalDecision.APPROVED)
                ? "Service Owner อนุมัติคำร้อง"
                : "Service Owner ไม่อนุมัติคำร้อง เหตุผล: " + dto.getReason();
        statusHistoryService.record(cr, oldStatus, newStatus, currentUser, note);

        return approvalMapper.toDto(savedApproval);

    }

    @Override
    public List<ApprovalResponseDto> getApprovalHistory(UUID id) {
        if (!changeRequestRepository.existsById(id)) {
            throw new RuntimeException("ไม่พบคำร้อง");
        }

        return approvalRepository.findByChangeRequestChangeId(id)
                .stream()
                .map(approvalMapper::toDto)
                .toList();
    }

    @Override
    public ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // ต้องผ่านการอนุมัติก่อนถึงจะดำเนินการได้ เดี่ยวมาจัดการ status ใหม่
        if(cr.getStatus() != ChangeStatus.APPROVED){
            throw new IllegalStateException("คำร้องนี้ยังไม่ผ่านการอนุมัติ ไม่สามารถบันทึกผลดำเนินการได้");
        }

        // เช็กว่าคนที่ส่งผลมา คือ Assignee ที่ถูกมอบหมายจริงไหม
        List<ChangeRequestAssignee> assignees = changeRequestAssigneeRepository.findByChangeRequestChangeId(id);

        boolean isAssigned = assignees.stream()
                .anyMatch(a -> Objects.equals(a.getAssigneeId(), currentUser.getId()));

        if (!isAssigned) {
            throw new IllegalStateException("คุณไม่ได้รับมอบหมายให้ดำเนินการคำร้องนี้");
        }
        // ถ้าไม่สำเร็จ ต้องระบุเหตุผล

        if(!dto.getSuccess() && (dto.getFailureReason() == null) || (dto.getFailureReason().isBlank()) ){
            throw new IllegalArgumentException("กรุณาระบุสาเหตุที่ดำเนินการไม่สำเร็จ");
        }

        // save
        ExecutionResults results = new ExecutionResults();
        results.setChangeRequest(cr);
        results.setExecutedBy(currentUser);
        results.setSuccess(dto.getSuccess());
        results.setFailureReason(dto.getFailureReason());
        results.setRollbackPerformed(dto.getRollbackPerformed());
        results.setRollbackNotes(dto.getRollbackNotes());
        results.setTestByOwnerTestResult(dto.getTestByOwnerTestResult());
        results.setTestByUserTestResult(dto.getTestByUserTestResult());
        results.setTestSecurityTestResult(dto.getTestSecurityTestResult());
        results.setNotes(dto.getNotes());

        ExecutionResults saved = executionResultRepository.save(results);


        // next status depend on result
        ChangeStatus oldStatus = cr.getStatus();
        ChangeStatus newStatus;
        String note;

        // state มั่วเดี่ยวมาเเก้
        if(dto.getSuccess()){
            newStatus = ChangeStatus.MONITORING;
            note =  "ดำเนินการสำเร็จ เข้าสู่ช่วงเฝ้าระวัง";
        }else if(dto.getRollbackPerformed()) {
            newStatus = ChangeStatus.IN_PROGRESS;
            note = "ดำเนินการไม่สำเร็จ กู้คืนระบบเรียบร้อย รอดำเนินการใหม่";
        }else {
            newStatus = ChangeStatus.EXECUTION_FAILED;
            note = "ดำเนินการไม่สำเร็จ: " + dto.getFailureReason();
        }

        // save history
        cr.setStatus(newStatus);
        changeRequestRepository.save(cr);
        statusHistoryService.record(cr,oldStatus,newStatus, currentUser, note);

        return executionResultMapper.toDto(results);
    }

    @Override
    public List<ExecutionResultResponseDto> getExecutionHistory(UUID id){
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));
        return executionResultRepository.findByChangeRequestChangeId(id).stream()
                .map(executionResultMapper::toDto)
                .toList();
    }

    // การปิดมันซับซ้อน เช็คอีกรอบ ว่ากระทบไหม รองรับทั้ง MONITORING และ EXECUTION_FAILED
    @Override
    public ChangeRequestResponseDto close(UUID id, ChangeRequestCloseDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        boolean isMonitoring = cr.getStatus() == ChangeStatus.MONITORING;
        boolean isExecutionFailed = cr.getStatus() == ChangeStatus.EXECUTION_FAILED;

        if (!isMonitoring && !isExecutionFailed) {
            throw new IllegalStateException("คำร้องนี้ยังไม่อยู่ในสถานะที่ปิดได้");
        }

        // เช็กระยะเฝ้าระวังเฉพาะกรณีมาจาก MONITORING เท่านั้น
        if (isMonitoring) {
            List<StatusHistory> histories = statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr);
            LocalDateTime monitoringStartedAt = histories.stream()
                    .filter(h -> h.getNewStatus() == ChangeStatus.MONITORING)
                    .reduce((first, second) -> second)
                    .map(StatusHistory::getChangedAt)
                    .orElseThrow(() -> new IllegalStateException("ไม่พบประวัติการเข้าสู่สถานะเฝ้าระวัง"));

            long businessDaysPassed = countBusinessDaysBetween(monitoringStartedAt, LocalDateTime.now());
            if (businessDaysPassed < MIN_MONITORING_BUSINESS_DAYS) {
                throw new IllegalStateException(
                        "ต้องเฝ้าระวังผลกระทบอย่างน้อย " + MIN_MONITORING_BUSINESS_DAYS +
                                " วันทำการ (ผ่านมาแล้ว " + businessDaysPassed + " วันทำการ)");
            }
        }

        ChangeStatus oldStatus = cr.getStatus();
        ChangeStatus newStatus;
        String note;

        boolean giveUp = Boolean.TRUE.equals(dto.getGiveUp());

        if (isExecutionFailed) {
            if (!giveUp) {
                throw new IllegalArgumentException("คำร้องที่ดำเนินการไม่สำเร็จ ต้องระบุ giveUp=true เพื่อปิดเป็นยุติการดำเนินการ");
            }
            newStatus = ChangeStatus.CLOSED_FAILED;
            note = "ยุติการดำเนินการ ไม่สำเร็จตามแผน: " + (dto.getNote() != null ? dto.getNote() : "");
        } else if (Boolean.TRUE.equals(dto.getImpactFound())) {
            newStatus = giveUp ? ChangeStatus.CLOSED_FAILED : ChangeStatus.IN_PROGRESS;
            note = giveUp
                    ? "พบผลกระทบและตัดสินใจยุติการดำเนินการ: " + (dto.getNote() != null ? dto.getNote() : "")
                    : "พบผลกระทบระหว่างเฝ้าระวัง ส่งกลับให้พิจารณาแนวทางใหม่: " + (dto.getNote() != null ? dto.getNote() : "");
        } else {
            newStatus = ChangeStatus.CLOSED_SUCCESS;
            note = "ไม่พบผลกระทบ ปิดคำร้องเรียบร้อย" + (dto.getNote() != null ? " หมายเหตุ: " + dto.getNote() : "");
        }

        cr.setStatus(newStatus);
        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, newStatus, currentUser, note);

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto cancel(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if (!cr.getRequester().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ยกเลิกคำร้องนี้");
        }

        // ยกเลิกได้แค่ตอนยังไม่เริ่มดำเนินการจริง
        if (cr.getStatus() != ChangeStatus.DRAFT && cr.getStatus() != ChangeStatus.SUBMITTED) {
            throw new IllegalStateException("ไม่สามารถยกเลิกคำร้องที่เริ่มดำเนินการแล้วได้");
        }

        // เปบี่ยนสถานะคำร้องเฉยๆไม่ลบออก
        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.CANCELLED);
        ChangeRequest saved = changeRequestRepository.save(cr);

        statusHistoryService.record(saved, oldStatus, ChangeStatus.CANCELLED, currentUser, "ผู้ร้องขอยกเลิกคำร้อง");

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public  ChangeRequestResponseDto acknowledge(UUID id, User currentUser){

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        if (cr.getStatus() != ChangeStatus.CLOSED_SUCCESS && cr.getStatus() != ChangeStatus.CLOSED_FAILED) {
            throw new IllegalStateException("คำร้องนี้ยังไม่ถูกปิด ไม่สามารถลงนามรับทราบได้");
        }

        cr.setAcknowledgedBy(currentUser);
        cr.setAcknowledgedAt(LocalDateTime.now());

        ChangeRequest saved = changeRequestRepository.save(cr);

        return  changeRequestMapper.toDto(saved);
    }

    // retry แล้วไปไหนต่อ status อะไร
    @Override
    public ChangeRequestResponseDto retry(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if (cr.getStatus() != ChangeStatus.EXECUTION_FAILED) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในสถานะที่ลองดำเนินการใหม่ได้");
        }
        // เช็คสิท PreAuthorize
        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.IN_PROGRESS);
        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.IN_PROGRESS, currentUser, "ลองดำเนินการใหม่อีกครั้ง");

        return changeRequestMapper.toDto(saved);


    }

    // ทำไว้เผื่อใช้เวลาที่ โดน reject แล้วไม่อยากสร้างคำร้องใหม่
    @Override
    public ChangeRequestResponseDto resubmit(UUID id, ChangeRequestSubmitDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if (cr.getStatus() != ChangeStatus.REJECTED) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในสถานะที่ถูกปฏิเสธ");
        }
        if (!cr.getRequester().getId().equals(currentUser.getId())) {
            throw new IllegalStateException("คุณไม่มีสิทธิ์ส่งคำร้องนี้ใหม่");
        }

        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId())
                .orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        cr.setChangeDetails(dto.getChangeDetails());
        cr.setUrgencyLevel(dto.getUrgency());
        cr.setSystem(system);

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.SUBMITTED);   // กลับเข้า Flow ใหม่ตั้งแต่ต้น

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.SUBMITTED, currentUser,
                "แก้ไขแล้วส่งคำร้องใหม่หลังถูกปฏิเสธ");

        return changeRequestMapper.toDto(saved);
    }


    private String generateChangeCode() {
        String year = String.valueOf(java.time.Year.now().getValue());
        long count = changeRequestRepository.count() + 1;
        return "CR-" + year + "-" + String.format("%04d", count);
    }

    private long countBusinessDaysBetween(LocalDateTime from, LocalDateTime to){
        long businessDays = 0;
        LocalDate current = from.toLocalDate();
        LocalDate end = to.toLocalDate();
        if(from.isAfter(to)){
            throw new IllegalArgumentException("วันที่สิ้นสุดมากกว่าวันที่เริ่ม");
        }
        while (!current.isAfter(end)){
            DayOfWeek day = current.getDayOfWeek();
            if(day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY){
                businessDays++;
            }
            current = current.plusDays(1);
        }
        return businessDays;
    }

    private boolean canView(ChangeRequest cr, User user) {
        // เจ้าของคำร้อง
        if (cr.getRequester().getId().equals(user.getId())) {
            return true;
        }
        // ผู้ถูกมอบหมาย
        if (cr.getChangeRequestAssignees() != null &&
                cr.getChangeRequestAssignees().stream()
                        .anyMatch(assignee -> assignee.getUser().getId().equals(user.getId()))) {
            return true;
        }

        List<Role> roles = user.getRoles().stream()
                .map(UserRole::getRole)
                .toList();

        // System Owner ของระบบนั้น ดูได้
        if (cr.getSystem() != null
                && cr.getSystem().getSystemOwn().getId().equals(user.getId())) {
            return true;
        }
        // Service Owner ของระบบนั้น ดูได้
        if (cr.getSystem() != null
                && cr.getSystem().getServiceOwn().getId().equals(user.getId())) {
            return true;
        }
        // Change Manager และ Admin เห็นได้ทุกคำร้อง (ดูแลกระบวนการโดยรวม)
        if (roles.contains(Role.CHANGE_MANAGER) || roles.contains(Role.ADMIN)) {
            return true;
        }

        return false;
    }


}
