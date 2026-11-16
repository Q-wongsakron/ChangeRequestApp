package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.ApprovalMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ChangeRequestMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ExecutionResultMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ImpactAnalysisMapper;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.util.BusinessDays;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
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

    // จำนวนวันทำการขั้นต่ำของการเฝ้าระวังก่อนปิดคำร้อง (ใช้ร่วมกับตัวปิดอัตโนมัติ)
    @org.springframework.beans.factory.annotation.Value("${app.monitoring.business-days:3}")
    private int minMonitoringBusinessDays = 3;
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
        requireSystemOwner(cr, currentUser);

        cr.setImpactLevel(dto.getImpactLevel());
        cr.setChangeType(dto.getChangeType());

        // MAJOR / EMERGENCY ต้องผ่านการอนุมัติของ CAB (ไม่ใช่ Service Owner ตาม flow Minor)
        boolean majorOrEmergency = dto.getChangeType() == ChangeType.MAJOR
                || dto.getChangeType() == ChangeType.EMERGENCY;
        cr.setRequiresCabApproval(majorOrEmergency);

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.SCREENING);

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.SCREENING, currentUser,
                "กำหนดระดับผลกระทบและประเภทการเปลี่ยนแปลง" + (majorOrEmergency ? " (ต้องอนุมัติโดย CAB)" : ""));
        return changeRequestMapper.toDto(saved);
    }

    @Override
    public List<ChangeRequestResponseDto> getByRequester(User requester) {
        return changeRequestRepository.findByRequester(requester).stream()
                .map(changeRequestMapper::toDto)
                .toList();
    }

    @Override
    public org.springframework.data.domain.Page<ChangeRequestResponseDto> getByRequester(
            User requester, ChangeStatus status, org.springframework.data.domain.Pageable pageable) {
        org.springframework.data.domain.Page<ChangeRequest> page = (status == null)
                ? changeRequestRepository.findByRequester(requester, pageable)
                : changeRequestRepository.findByRequesterAndStatus(requester, status, pageable);
        return page.map(changeRequestMapper::toDto);
    }

    @Override
    public List<ChangeRequestResponseDto> getMyTasks(User currentUser) {
        List<Role> roles = currentUser.getRoles().stream()
                .map(UserRole::getRole)
                .toList();

        List<ChangeRequest> result = new ArrayList<>();
        if (roles.contains(Role.SYSTEM_OWNER)){
            // เห็นเฉพาะคำร้องของระบบที่ตัวเองเป็น System Owner
            result.addAll(changeRequestRepository.findByStatusAndSystemSystemOwn(ChangeStatus.SUBMITTED, currentUser));
        }

        if (roles.contains(Role.SERVICE_OWNER)){
            result.addAll(changeRequestRepository.findByStatusAndSystemServiceOwn(ChangeStatus.SCREENING, currentUser));
            result.addAll(changeRequestRepository.findByStatusAndSystemServiceOwn(ChangeStatus.APPROVED, currentUser));
            // งานค้าง: คำร้องที่ปิดแล้วแต่ยังไม่ได้ลงนามรับทราบ
            result.addAll(changeRequestRepository.findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus.CLOSED_SUCCESS, currentUser));
            result.addAll(changeRequestRepository.findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus.CLOSED_FAILED, currentUser));
        }

        if (roles.contains(Role.CAB)){
            result.addAll(changeRequestRepository.findByStatusAndRequiresCabApprovalTrue(ChangeStatus.PENDING_APPROVAL));
        }

        if (roles.contains(Role.ASSIGNEE)){
            result.addAll(changeRequestRepository.findByChangeRequestAssigneesUserId(currentUser.getId()));
        }

        return result.stream().distinct().map(changeRequestMapper::toDto).toList();




    }

    @Override
    public ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(()-> new RuntimeException("ไม่พบคำร้องนี้"));

        if(cr.getStatus() != ChangeStatus.SCREENING){
            throw new IllegalStateException("คำร้องนี้ต้องถูกจัดประเภทก่อนจึงจะวิเคราะห์ผลกระทบได้");
        }
        requireSystemOwner(cr, currentUser);

        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).orElse(new ImpactAnalyses());

        impact.setChangeRequest(cr);
        impact.setAffectedSystems(dto.getAffectSystems());
        impact.setRisks(dto.getRisks());
        impact.setMitigationMeasures(dto.getMitigationMeasures());
        impact.setHasBackupPlan(dto.getHasBackupPlan());
        impact.setHasChangePlan(dto.getHasChangePlan());
        impact.setHasRollbackPlan(dto.getHasRollBackPlan());
        impact.setChangePlanDetail(dto.getChanePlanDetail());
        impact.setRollbackPlanDetail(dto.getRollbackPlanDetail());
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
    public List<StatusHistoryResponseDto> getStatusHistory(UUID changeRequestId) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        return statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr).stream()
                .map(h -> {
                    StatusHistoryResponseDto dto = new StatusHistoryResponseDto();
                    dto.setStatusHistoryId(h.getStatusHistoryId());
                    dto.setOldStatus(h.getOldStatus());
                    dto.setNewStatus(h.getNewStatus());
                    dto.setNote(h.getNote());
                    dto.setChangedByName(h.getChangedBy() != null ? h.getChangedBy().getFullName() : null);
                    dto.setChangedAt(h.getChangedAt());
                    return dto;
                })
                .toList();
    }

    @Override
    public ChangeRequestResponseDto assignAssignee(UUID changeRequestId, AssignAssigneeDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));

        if(cr.getStatus() != ChangeStatus.SCREENING){
            throw new IllegalArgumentException("คำร้องนี้ต้องจัดประเภทก่อนจึงจะมอบหมายผู้รับผิดชอบได้");
        }
        requireServiceOwner(cr, currentUser);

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

        // ตรวจว่าผู้อนุมัติต้องเป็นใครตามประเภทการเปลี่ยนแปลง
        boolean requiresCab = Boolean.TRUE.equals(cr.getRequiresCabApproval());
        boolean isCab = currentUser.getRoles().stream().anyMatch(r -> r.getRole() == Role.CAB);
        if (requiresCab) {
            if (!isCab) {
                throw new AccessDeniedException("คำร้องประเภท Major/Emergency ต้องอนุมัติโดย CAB เท่านั้น");
            }
        } else {
            requireServiceOwner(cr, currentUser);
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

        String approverLabel = requiresCab ? "CAB" : "Service Owner";
        String note = (dto.getDecision() == ApprovalDecision.APPROVED)
                ? approverLabel + " อนุมัติคำร้อง"
                : approverLabel + " ไม่อนุมัติคำร้อง เหตุผล: " + dto.getReason();
        statusHistoryService.record(cr, oldStatus, newStatus, currentUser, note);

        return approvalMapper.toDto(savedApproval);

    }

    @Override
    public List<ApprovalResponseDto> getApprovalHistory(UUID id) {
        if (!changeRequestRepository.existsById(id)) {
            throw new RuntimeException("ไม่พบคำร้อง");
        }

        return approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(id)
                .stream()
                .map(approvalMapper::toDto)
                .toList();
    }

    @Override
    public ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // ต้องผ่านการอนุมัติ (หรืออยู่ระหว่างลองใหม่หลังกู้คืน) จึงจะบันทึกผลได้
        if (cr.getStatus() != ChangeStatus.APPROVED && cr.getStatus() != ChangeStatus.IN_PROGRESS) {
            throw new IllegalStateException("คำร้องนี้ยังไม่ผ่านการอนุมัติ ไม่สามารถบันทึกผลดำเนินการได้");
        }

        // เช็กว่าคนที่ส่งผลมา คือ Assignee ที่ถูกมอบหมายจริงไหม
        // ต้องเทียบ "user id" ของผู้ถูกมอบหมาย (a.getUser().getId()) ไม่ใช่ id ของแถวมอบหมาย (a.getAssigneeId())
        List<ChangeRequestAssignee> assignees = changeRequestAssigneeRepository.findByChangeRequestChangeId(id);

        boolean isAssigned = assignees.stream()
                .anyMatch(a -> a.getUser() != null && Objects.equals(a.getUser().getId(), currentUser.getId()));

        if (!isAssigned) {
            throw new IllegalStateException("คุณไม่ได้รับมอบหมายให้ดำเนินการคำร้องนี้");
        }

        // ถ้าไม่สำเร็จ ต้องระบุเหตุผล
        boolean success = Boolean.TRUE.equals(dto.getSuccess());
        if (!success && (dto.getFailureReason() == null || dto.getFailureReason().isBlank())) {
            throw new IllegalArgumentException("กรุณาระบุสาเหตุที่ดำเนินการไม่สำเร็จ");
        }

        // save
        ExecutionResults results = new ExecutionResults();
        results.setChangeRequest(cr);
        results.setExecutedBy(currentUser);
        results.setSuccess(success);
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
        if (success) {
            newStatus = ChangeStatus.MONITORING;
            note =  "ดำเนินการสำเร็จ เข้าสู่ช่วงเฝ้าระวัง";
        } else if (Boolean.TRUE.equals(dto.getRollbackPerformed())) {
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
        requireSystemOwner(cr, currentUser);

        // เช็กระยะเฝ้าระวังเฉพาะกรณีมาจาก MONITORING เท่านั้น
        if (isMonitoring) {
            List<StatusHistory> histories = statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr);
            LocalDateTime monitoringStartedAt = histories.stream()
                    .filter(h -> h.getNewStatus() == ChangeStatus.MONITORING)
                    .reduce((first, second) -> second)
                    .map(StatusHistory::getChangedAt)
                    .orElseThrow(() -> new IllegalStateException("ไม่พบประวัติการเข้าสู่สถานะเฝ้าระวัง"));

            long businessDaysPassed = BusinessDays.between(monitoringStartedAt, LocalDateTime.now());
            if (businessDaysPassed < minMonitoringBusinessDays) {
                throw new IllegalStateException(
                        "ต้องเฝ้าระวังผลกระทบอย่างน้อย " + minMonitoringBusinessDays +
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
        if (cr.getAcknowledgedBy() != null) {
            throw new IllegalStateException("คำร้องนี้ได้รับการลงนามรับทราบแล้ว");
        }
        requireServiceOwner(cr, currentUser);

        cr.setAcknowledgedBy(currentUser);
        cr.setAcknowledgedAt(LocalDateTime.now());

        ChangeRequest saved = changeRequestRepository.save(cr);

        // บันทึกเป็นประวัติ (สถานะเดิม) เพื่อให้มีร่องรอย + แจ้งเตือนเจ้าของ/ผู้รับผิดชอบ
        statusHistoryService.record(saved, saved.getStatus(), saved.getStatus(), currentUser,
                "Service Owner ลงนามรับทราบผลการปิดคำร้อง");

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
        if (!(isAssignedTo(cr, currentUser) || isSystemOwnerOf(cr, currentUser) || hasRole(currentUser, Role.ADMIN))) {
            throw new AccessDeniedException("ต้องเป็นผู้ได้รับมอบหมายหรือ System Owner ของคำร้องนี้เท่านั้น");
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


    @Override
    public ChangeRequestResponseDto cloneAsNew(UUID id, User currentUser) {
        ChangeRequest src = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(src, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }

        ChangeRequest copy = new ChangeRequest();
        copy.setRequester(currentUser);
        copy.setChangeDetails(src.getChangeDetails());
        copy.setUrgencyLevel(src.getUrgencyLevel());
        copy.setSystem(src.getSystem());
        copy.setExpectedCompletionData(src.getExpectedCompletionData());
        copy.setStatus(ChangeStatus.DRAFT);
        copy.setRequiresCabApproval(false);

        ChangeRequest saved = changeRequestRepository.save(copy);
        String ref = (src.getChangeCode() != null ? src.getChangeCode() : "ฉบับร่าง");
        statusHistoryService.record(saved, null, ChangeStatus.DRAFT, currentUser,
                "สร้างคำร้องใหม่ (คัดลอกจาก " + ref + ")");
        return changeRequestMapper.toDto(saved);
    }

    private String generateChangeCode() {
        String year = String.valueOf(java.time.Year.now().getValue());
        long count = changeRequestRepository.count() + 1;
        return "CR-" + year + "-" + String.format("%04d", count);
    }

    private long countBusinessDaysBetween(LocalDateTime from, LocalDateTime to){
        return BusinessDays.between(from, to);
    }

    @Override
    public boolean canView(UUID changeRequestId, User user) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElse(null);
        return cr != null && canView(cr, user);
    }

    @Override
    public ChangeRequestResponseDto logMonitoring(UUID id, MonitoringLogDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (cr.getStatus() != ChangeStatus.MONITORING) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในช่วงเฝ้าระวัง");
        }
        if (!(isSystemOwnerOf(cr, currentUser) || isAssignedTo(cr, currentUser) || hasRole(currentUser, Role.ADMIN))) {
            throw new AccessDeniedException("ต้องเป็น System Owner หรือผู้ได้รับมอบหมายของคำร้องนี้เท่านั้น");
        }
        if (dto.getNote() == null || dto.getNote().isBlank()) {
            throw new IllegalArgumentException("กรุณาระบุรายละเอียดการเฝ้าระวัง");
        }
        // บันทึกเป็น log (สถานะเดิม = สถานะใหม่) ไม่เปลี่ยนสถานะ
        statusHistoryService.record(cr, ChangeStatus.MONITORING, ChangeStatus.MONITORING, currentUser,
                "บันทึกการเฝ้าระวัง: " + dto.getNote());
        return changeRequestMapper.toDto(cr);
    }

    @Override
    public ChangeRequestResponseDto reportMonitoringIssue(UUID id, MonitoringLogDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (cr.getStatus() != ChangeStatus.MONITORING) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในช่วงเฝ้าระวัง");
        }
        requireSystemOwner(cr, currentUser);
        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(ChangeStatus.IN_PROGRESS);   // กลับไปดำเนินการใหม่
        ChangeRequest saved = changeRequestRepository.save(cr);
        String suffix = (dto.getNote() != null && !dto.getNote().isBlank()) ? ": " + dto.getNote() : "";
        statusHistoryService.record(saved, oldStatus, ChangeStatus.IN_PROGRESS, currentUser,
                "พบผลกระทบระหว่างเฝ้าระวัง ส่งกลับดำเนินการใหม่" + suffix);
        return changeRequestMapper.toDto(saved);
    }

    /* ---------- ownership / role helpers ---------- */

    private boolean hasRole(User user, Role role) {
        return user.getRoles() != null && user.getRoles().stream().anyMatch(r -> r.getRole() == role);
    }

    private boolean isSystemOwnerOf(ChangeRequest cr, User user) {
        return cr.getSystem() != null && cr.getSystem().getSystemOwn() != null
                && cr.getSystem().getSystemOwn().getId().equals(user.getId());
    }

    private boolean isServiceOwnerOf(ChangeRequest cr, User user) {
        return cr.getSystem() != null && cr.getSystem().getServiceOwn() != null
                && cr.getSystem().getServiceOwn().getId().equals(user.getId());
    }

    private boolean isAssignedTo(ChangeRequest cr, User user) {
        return cr.getChangeRequestAssignees() != null && cr.getChangeRequestAssignees().stream()
                .anyMatch(a -> a.getUser() != null && a.getUser().getId().equals(user.getId()));
    }

    private void requireSystemOwner(ChangeRequest cr, User user) {
        if (isSystemOwnerOf(cr, user) || hasRole(user, Role.CHANGE_MANAGER) || hasRole(user, Role.ADMIN)) {
            return;
        }
        throw new AccessDeniedException("ต้องเป็น System Owner ของระบบนี้เท่านั้น");
    }

    private void requireServiceOwner(ChangeRequest cr, User user) {
        if (isServiceOwnerOf(cr, user) || hasRole(user, Role.ADMIN)) {
            return;
        }
        throw new AccessDeniedException("ต้องเป็น Service Owner ของระบบนี้เท่านั้น");
    }

    private boolean canView(ChangeRequest cr, User user) {        // เจ้าของคำร้อง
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
