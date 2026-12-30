package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.InitialDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RejectedStage;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardAckStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.StandardRecordStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.mappers.ApprovalMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ChangeRequestMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ExecutionResultMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ImpactAnalysisMapper;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.util.BusinessDays;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    private final AttachmentRepository attachmentRepository;

    // จำนวนวันทำการขั้นต่ำของการเฝ้าระวังก่อนปิดคำร้อง (ใช้ร่วมกับตัวปิดอัตโนมัติ)
    @org.springframework.beans.factory.annotation.Value("${app.monitoring.business-days:3}")
    private int minMonitoringBusinessDays = 3;
    private final StatusHistoryRepository statusHistoryRepository;

    private final com.wongsakronDBD.ChangeRequest.services.SystemOwnerAssignmentService systemOwnerAssignmentService;
    private final com.wongsakronDBD.ChangeRequest.repositories.StandardChangeRecordRepository standardChangeRecordRepository;
    private final com.wongsakronDBD.ChangeRequest.services.Impl.workflow.MajorChangeWorkflow majorChangeWorkflow;
    private final com.wongsakronDBD.ChangeRequest.services.Impl.workflow.EmergencyChangeWorkflow emergencyChangeWorkflow;
    private final com.wongsakronDBD.ChangeRequest.services.NotificationService notificationService;
    private final com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver notificationRecipientResolver;
    private final com.wongsakronDBD.ChangeRequest.services.SystemRequestApproverService systemRequestApproverService;

    public ChangeRequestServiceImpl(ChangeRequestRepository changeRequestRepository, StatusHistoryService statusHistoryService, ChangeRequestMapper changeRequestMapper, SystemsOwnRepository systemsOwnRepository, ImpactAnalysisRepository impactAnalysisRepository, ImpactAnalysisMapper impactAnalysisMapper, UserRepository userRepository, ApprovalRepository approvalRepository, ApprovalMapper approvalMapper, ChangeRequestAssigneeRepository changeRequestAssigneeRepository, ExecutionResultRepository executionResultRepository, ExecutionResultMapper executionResultMapper, StatusHistoryRepository statusHistoryRepository, AttachmentRepository attachmentRepository, com.wongsakronDBD.ChangeRequest.services.SystemOwnerAssignmentService systemOwnerAssignmentService, com.wongsakronDBD.ChangeRequest.repositories.StandardChangeRecordRepository standardChangeRecordRepository, com.wongsakronDBD.ChangeRequest.services.Impl.workflow.MajorChangeWorkflow majorChangeWorkflow, com.wongsakronDBD.ChangeRequest.services.Impl.workflow.EmergencyChangeWorkflow emergencyChangeWorkflow, com.wongsakronDBD.ChangeRequest.services.NotificationService notificationService, com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver notificationRecipientResolver, com.wongsakronDBD.ChangeRequest.services.SystemRequestApproverService systemRequestApproverService) {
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
        this.attachmentRepository = attachmentRepository;
        this.systemOwnerAssignmentService = systemOwnerAssignmentService;
        this.standardChangeRecordRepository = standardChangeRecordRepository;
        this.majorChangeWorkflow = majorChangeWorkflow;
        this.emergencyChangeWorkflow = emergencyChangeWorkflow;
        this.notificationService = notificationService;
        this.notificationRecipientResolver = notificationRecipientResolver;
        this.systemRequestApproverService = systemRequestApproverService;
    }

    @Override
    public ChangeRequestResponseDto createDraft(ChangeRequestCreateDto dto, User currentUser) {

        ChangeRequest cr  = changeRequestMapper.toEntity(dto, currentUser);
        cr.setStatus(ChangeStatus.DRAFT);
        // Standard (Pre-Approved) เลือกได้ตั้งแต่สร้างร่าง (ค่า null = ไม่ใช่ Standard)
        cr.setStandardPreApproved(Boolean.TRUE.equals(dto.getStandardPreApproved()));
        if (dto.getSponsorSystemAdminId() != null) {
            cr.setSponsorSystemAdmin(userRepository.findById(dto.getSponsorSystemAdminId())
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน")));
        }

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
        ChangeRequestResponseDto dto = changeRequestMapper.toDto(cr);
        applyPermissions(cr, currentUser, dto);
        return dto;
    }

    /**
     * คำนวณสิทธิ์การกระทำของผู้ใช้ปัจจุบันต่อคำร้องนี้ (ให้ UI ตรงกับสิทธิ์จริงฝั่ง backend)
     * ค่าต้องสอดคล้องกับ @PreAuthorize ของแต่ละ endpoint + guard ใน service
     */
    private void applyPermissions(ChangeRequest cr, User user, ChangeRequestResponseDto dto) {
        ChangeStatus s = cr.getStatus();
        boolean owner = cr.getRequester() != null && cr.getRequester().getId().equals(user.getId());
        boolean sysOwner = hasRole(user, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(user, cr);
        boolean svcOwner = isServiceOwnerOf(cr, user);
        boolean cm = hasRole(user, Role.CHANGE_MANAGER);
        boolean admin = hasRole(user, Role.ADMIN);
        boolean assigned = isAssignedTo(cr, user);
        boolean closed = (s == ChangeStatus.CLOSED_SUCCESS || s == ChangeStatus.CLOSED_FAILED);

        dto.setAssignedToMe(assigned);
        dto.setCanSubmit(s == ChangeStatus.DRAFT && (owner || admin));
        dto.setCanEditDraft(s == ChangeStatus.DRAFT && (owner || admin || cm || sysOwner));
        dto.setCanEditAny(cm || admin);
        dto.setCanCancel((s == ChangeStatus.DRAFT || s == ChangeStatus.SUBMITTED) && (owner || admin));
        dto.setCanResubmit(s == ChangeStatus.REJECTED && (owner || admin));
        boolean initialPending = cr.getInitialDecision() == InitialDecision.PENDING;
        // พิจารณารับคำร้องเบื้องต้น: "ผู้อนุมัติคำร้อง" ของระบบนั้น (+ ADMIN)
        // ถ้าระบบยังไม่ตั้งผู้อนุมัติ → ให้ System Owner ที่มอบหมาย / Change Manager ทำแทนได้
        boolean requestApprover = isRequestApprover(user, cr);
        boolean initialFallback = !systemHasRequestApprovers(cr) && (cm || sysOwner);
        dto.setCanInitialDecide(s == ChangeStatus.SUBMITTED && initialPending && (requestApprover || admin || initialFallback));
        dto.setInitialDecision(cr.getInitialDecision());
        dto.setRejectedStage(cr.getRejectedStage());
        dto.setInitialDecisionNote(cr.getInitialDecisionNote());
        dto.setInitialDecidedByName(cr.getInitialDecidedBy() != null ? cr.getInitialDecidedBy().getFullName() : null);
        dto.setInitialDecidedAt(cr.getInitialDecidedAt());
        dto.setCanAnalyze((s == ChangeStatus.SCREENING || s == ChangeStatus.PENDING_REVIEW) && (sysOwner || cm || admin));
        dto.setCanReview(s == ChangeStatus.PENDING_REVIEW && (cm || admin));
        dto.setCanApprove(s == ChangeStatus.PENDING_APPROVAL && isApproverFor(cr, user));
        dto.setCanExecute((s == ChangeStatus.APPROVED || s == ChangeStatus.IN_PROGRESS) && (assigned || admin));
        // แก้ไขผลการดำเนินงานได้ตราบใดที่ "ยังไม่ปิดคำร้อง" และอยู่ในช่วงหลังอนุมัติ (Assignee ที่มอบหมาย หรือ ADMIN)
        boolean execStage = s == ChangeStatus.APPROVED || s == ChangeStatus.IN_PROGRESS
                || s == ChangeStatus.MONITORING || s == ChangeStatus.EXECUTION_FAILED;
        dto.setCanEditExecution(!closed && execStage && (assigned || admin));
        // D5: ปิดได้เฉพาะ Assignee ที่ถูกมอบหมาย (หรือ ADMIN)
        dto.setCanClose((s == ChangeStatus.MONITORING || s == ChangeStatus.EXECUTION_FAILED) && (assigned || admin));
        dto.setCanMonitorLog(s == ChangeStatus.MONITORING && (sysOwner || assigned || cm || admin));
        dto.setCanMonitorIssue(s == ChangeStatus.MONITORING && (sysOwner || cm || admin));
        dto.setCanRetry(s == ChangeStatus.EXECUTION_FAILED && (assigned || sysOwner || cm || admin));
        // เปิดคำร้องกู้คืนได้ทุก flow (Minor/Major/Emergency) เมื่ออยู่ช่วงหลังอนุมัติขึ้นไป
        // — Standard (pre-approved) คงเดิม: ไม่ใช้ส่วนนี้ (เป็น flow บันทึก+รับทราบ)
        dto.setCanRollback(rollbackOpenable(s) && (assigned || sysOwner || cm || admin) && !cr.isStandardPreApproved());
        // ลงนามรับทราบได้: Service Owner ของระบบ หรือ System Owner ของระบบ+ฝ่ายนั้น (หรือ ADMIN)
        dto.setCanAcknowledge(closed && (svcOwner || sysOwner || admin) && cr.getAcknowledgedBy() == null && !cr.isStandardPreApproved());

        // ----- Standard (Pre-Approved): แบบบันทึก ISMS-3FM-012 -----
        boolean standard = cr.isStandardPreApproved();
        StandardChangeRecord stdRec = standard
                ? standardChangeRecordRepository.findByChangeRequestChangeId(cr.getChangeId()).orElse(null)
                : null;
        StandardRecordStatus stdStatus = stdRec != null ? stdRec.getRecordStatus() : null;
        boolean stdAcked = stdRec != null && stdRec.getAckStatus() == StandardAckStatus.ACKNOWLEDGED;
        dto.setStandardPreApproved(standard);
        dto.setStandardRecordStatus(stdStatus != null ? stdStatus.name() : null);
        dto.setCanClaimStandard(false);
        dto.setCanEditStandard(standard && s == ChangeStatus.IN_PROGRESS && (owner || admin) && !stdAcked);
        dto.setCanSubmitStandardAck(standard && s == ChangeStatus.IN_PROGRESS && (owner || admin) && !stdAcked);
        dto.setStandardRecordFilled(stdRec != null && !isBlank(stdRec.getSteps())
                && !isBlank(stdRec.getResultDetail()) && stdRec.getTestResult() != null);
        dto.setCanAcknowledgeStandard(standard && s == ChangeStatus.IN_PROGRESS
                && stdStatus == StandardRecordStatus.AWAITING_ACK && !stdAcked && (sysOwner || cm || admin));
    }

    /** เปิดคำร้องกู้คืน (Rollback Request) ได้หรือไม่ — รองรับทุกประเภท (Minor/Standard/Major/Emergency) */
    private static boolean rollbackOpenable(ChangeStatus s) {
        return switch (s) {
            case APPROVED, IN_PROGRESS, MONITORING, EXECUTION_FAILED, CLOSED_SUCCESS,
                 IMPLEMENTING, ROLLED_BACK, AWAITING_CAB_ACK, EMERGENCY_ASSIGNED, AWAITING_ACK -> true;
            default -> false;
        };
    }

    @Override
    public ChangeRequestResponseDto update(UUID id, ChangeRequestUpdateDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));

        boolean isOwner = cr.getRequester() != null && cr.getRequester().getId().equals(currentUser.getId());
        boolean isSystemOwner = hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr);
        // Change Manager มีสิทธิ์เทียบเท่า System Owner และแก้ไขได้ทุกอย่าง/ทุกสถานะ (ADMIN ทำได้ทุกอย่างเช่นกัน)
        boolean isPrivileged = hasRole(currentUser, Role.CHANGE_MANAGER) || hasRole(currentUser, Role.ADMIN);

        if (!isOwner && !isSystemOwner && !isPrivileged) {
            throw new IllegalStateException("คุณไม่มีสิทธิ์แก้ไขคำร้องนี้");
        }

        if (cr.getStatus() != ChangeStatus.DRAFT && !isPrivileged) {
            throw new IllegalStateException("แก้ไขได้เฉพาะคำร้องที่ยังเป็นร่างเท่านั้น");
        }

        if(dto.getChangeDetails() != null) cr.setChangeDetails(dto.getChangeDetails());
        if(dto.getChangeReason() != null) cr.setChangeReason(dto.getChangeReason());
        if(dto.getIncidentId() != null) cr.setIncidentId(dto.getIncidentId());
        if(dto.getUrgency() != null) cr.setRequesterUrgency(dto.getUrgency());
        if(dto.getChangeCategory() != null) cr.setChangeCategory(dto.getChangeCategory());
        if(dto.getStandardPreApproved() != null) cr.setStandardPreApproved(dto.getStandardPreApproved());
        if(dto.getSystemId() != null){
            SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId()).orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));
            cr.setSystem(system);
        }

        if(dto.getExpectedCompletionDate() != null) cr.setExpectedCompletionData(dto.getExpectedCompletionDate());

        // ถ้ามีการกำหนด ระบบ/สาย ในการบันทึกนี้ → ต้องมี System Owner ของ (ระบบ + สาย) มิฉะนั้นห้ามบันทึก
        if (dto.getSystemId() != null || dto.getChangeCategory() != null) {
            requireSystemOwnerConfigured(cr);
        }

        // ข้อมูลผู้ร้องขอบุคคลภายนอก
        if(dto.getExternalRequester() != null) cr.setExternalRequester(dto.getExternalRequester());
        if(dto.getExternalRequesterName() != null) cr.setExternalRequesterName(dto.getExternalRequesterName());
        if(dto.getExternalRequesterPosition() != null) cr.setExternalRequesterPosition(dto.getExternalRequesterPosition());
        if(dto.getExternalRequesterPhone() != null) cr.setExternalRequesterPhone(dto.getExternalRequesterPhone());
        if(dto.getExternalRequesterEmail() != null) cr.setExternalRequesterEmail(dto.getExternalRequesterEmail());
        if(dto.getExternalRequesterDepartment() != null) cr.setExternalRequesterDepartment(dto.getExternalRequesterDepartment());
        if(dto.getSponsorSystemAdminId() != null) {
            cr.setSponsorSystemAdmin(userRepository.findById(dto.getSponsorSystemAdminId())
                    .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน")));
        }

        ChangeRequest saved = changeRequestRepository.save(cr);

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto submit(UUID id, ChangeRequestSubmitDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));
        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId()).orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        if(!cr.getRequester().getId().equals(currentUser.getId()) && !hasRole(currentUser, Role.ADMIN)){
            throw new IllegalStateException("คุณไม่มีสิทธิ์ในคำร้องนี้");
        }
        // ส่งคำร้องได้เฉพาะสถานะฉบับร่าง (DRAFT) — กันการส่งซ้ำคำร้องที่อนุมัติ/ปิดไปแล้ว
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.DRAFT) {
            throw new IllegalStateException("ส่งคำร้องได้เฉพาะสถานะฉบับร่าง (DRAFT) เท่านั้น");
        }

        cr.setChangeDetails(dto.getChangeDetails());
        cr.setRequesterUrgency(dto.getUrgency());
        cr.setSystem(system);
        // อย่าเซ็ตทับเป็น null ถ้าไม่ส่งค่ามา (ค่าที่บันทึกไว้ตอนขั้นก่อนหน้าต้องคงอยู่)
        if (dto.getExpectedCompletionDate() != null) cr.setExpectedCompletionData(dto.getExpectedCompletionDate());
        if (dto.getIncidentId() != null) cr.setIncidentId(dto.getIncidentId());

        // ประเภทการเปลี่ยนแปลง (Hardware/Application) — บังคับเลือกก่อนส่ง
        if (dto.getChangeCategory() != null) {
            cr.setChangeCategory(dto.getChangeCategory());
        }
        if (dto.getCodePrefix() != null) {
            cr.setCodePrefix(dto.getCodePrefix());
        }
        if (cr.getChangeCategory() == null) {
            throw new IllegalStateException("กรุณาเลือกประเภทการเปลี่ยนแปลง (Hardware/Application)");
        }
        // ต้องมี System Owner ของ (ระบบ + สาย) ก่อนจึงจะส่งคำร้องได้
        requireSystemOwnerConfigured(cr);

        // คำร้องที่ส่งเข้ามาใหม่ → รอพิจารณารับคำร้องเบื้องต้น (PENDING)
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setRejectedStage(null);

        // Standard (Pre-Approved): ข้ามขั้นอนุมัติทั้งหมด → เริ่มดำเนินการทันที
        // (คงค่าไว้ถ้าร่างถูกสร้างเป็น Standard ไว้แล้ว แม้ body ที่ส่งมาไม่ระบุ)
        boolean standard = Boolean.TRUE.equals(dto.getStandardPreApproved()) || cr.isStandardPreApproved();
        cr.setStandardPreApproved(standard);
        if (standard) {
            cr.setChangeType(ChangeType.STANDARD);
            cr.setRequiresCabApproval(false);
            cr.setInitialDecision(InitialDecision.APPROVED);
            cr.setInitialDecisionNote("Standard (Pre-Approved) — ดำเนินการได้ทันที");
        }

        // ฟอร์มหน้า 1 กำหนดให้กรอก "รายละเอียด พร้อมด้วยเหตุผล"
        if (isBlank(dto.getChangeReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลการเปลี่ยนแปลง");
        }
        cr.setChangeReason(dto.getChangeReason());

        // ผู้ร้องขอบุคคลภายนอก: ต้องมีชื่อผู้ร้อง + ผู้ดูแลระบบ จนท. DBD ที่ลงนามกำกับ
        applyExternalRequester(cr, dto);

        ChangeStatus oldStatus = cr.getStatus();
        cr.setStatus(standard ? ChangeStatus.IN_PROGRESS : ChangeStatus.SUBMITTED);
        cr.setSubmittedAt(LocalDateTime.now());

        // ออกรหัสคำร้องครั้งเดียว (change_code + monthly_report_code ใช้ค่าเดียวกัน) — ไม่เปลี่ยนเมื่อ submit/resubmit ซ้ำ
        // ยังไม่ทราบประเภทจริงตอนสร้าง → ใช้ REF (ผู้ร้องขอ) ; Standard (Pre-Approved) → STD อัตโนมัติ
        // รหัสจริง (CHI/CHS/CHN/CHM) จะถูกกำหนดตอน Change Manager ลงนามทบทวน
        if (isBlank(cr.getChangeCode())) {
            cr.setCodePrefix(standard ? ChangeCodePrefix.STD : ChangeCodePrefix.REF);
            String code = generateChangeCode(cr);
            cr.setChangeCode(code);
            if (isBlank(cr.getMonthlyReportCode())) {
                cr.setMonthlyReportCode(code);
            }
        }

        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, saved.getStatus(), currentUser,
                standard ? "ยืนยันส่งคำร้อง (Standard Pre-Approved) — เริ่มดำเนินการทันที" : "ผู้ร้องขอยืนยันส่งคำร้อง");

        // Standard (Pre-Approved): สร้างแบบบันทึก ISMS-3FM-012 (1:1) ให้อัตโนมัติ โดยผู้ดำเนินการ = ผู้ร้องขอ
        if (standard && standardChangeRecordRepository.findByChangeRequestChangeId(saved.getChangeId()).isEmpty()) {
            StandardChangeRecord rec = new StandardChangeRecord();
            rec.setChangeRequest(saved);
            rec.setOperator(saved.getRequester());
            rec.setOperatorAt(LocalDateTime.now());
            rec.setRecordStatus(StandardRecordStatus.IN_PROGRESS);
            standardChangeRecordRepository.save(rec);
        }

        return changeRequestMapper.toDto(saved);
    }

    @Override
    @Transactional
    public ChangeRequestResponseDto initialDecision(UUID id, InitialDecisionDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        // state guard: เฉพาะ SUBMITTED
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.SUBMITTED) {
            throw new IllegalStateException("พิจารณารับคำร้องได้เฉพาะคำร้องที่อยู่ในสถานะ 'ส่งคำขอแล้ว' เท่านั้น");
        }
        if (cr.getInitialDecision() == InitialDecision.APPROVED) {
            throw new IllegalStateException("คำร้องนี้ผ่านการพิจารณารับแล้ว");
        }
        if (cr.getInitialDecision() == InitialDecision.REJECTED) {
            throw new IllegalStateException("คำร้องนี้ถูกไม่อนุมัติไปแล้ว");
        }

        // สิทธิ์: "ผู้อนุมัติคำร้อง" ของระบบนั้น หรือ ADMIN
        // ถ้าระบบยังไม่ตั้งผู้อนุมัติ → ให้ System Owner ที่มอบหมาย / Change Manager ทำแทนได้
        boolean cm = hasRole(currentUser, Role.CHANGE_MANAGER);
        boolean assignedSysOwner = hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr);
        boolean requestApprover = isRequestApprover(currentUser, cr);
        boolean fallback = !systemHasRequestApprovers(cr) && (cm || assignedSysOwner);
        if (!requestApprover && !hasRole(currentUser, Role.ADMIN) && !fallback) {
            throw new AccessDeniedException("เฉพาะ 'ผู้อนุมัติคำร้อง' ของระบบนี้ หรือผู้ดูแลระบบ เท่านั้น");
        }

        if (dto.getDecision() == ApprovalDecision.REJECTED && (dto.getNote() == null || dto.getNote().isBlank())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลในการไม่อนุมัติ");
        }

        // ล็อกการลงนามพิจารณารับคำร้อง: ตั้งครั้งแรกเท่านั้น — แก้ไขภายหลังไม่เปลี่ยนผู้ลงนาม/วันที่
        if (cr.getInitialDecidedBy() == null) {
            cr.setInitialDecidedBy(currentUser);
            cr.setInitialDecidedAt(LocalDateTime.now());
            cr.setInitialDecisionNote(dto.getNote());
        }

        ChangeStatus oldStatus = cr.getStatus();
        if (dto.getDecision() == ApprovalDecision.APPROVED) {
            cr.setInitialDecision(InitialDecision.APPROVED);
            // อนุมัติรับคำร้อง → เข้าสู่ขั้นที่ System Owner วิเคราะห์ผลกระทบ + จัดระดับ + มอบหมาย
            // (เดิมมีขั้น "classify" แยก ถูกยุบรวมเข้ากับขั้นวิเคราะห์ผลกระทบแล้ว)
            cr.setStatus(ChangeStatus.SCREENING);
            ChangeRequest saved = changeRequestRepository.save(cr);
            statusHistoryService.record(saved, oldStatus, ChangeStatus.SCREENING, currentUser,
                    "พิจารณารับคำร้องเบื้องต้น: อนุมัติ — เข้าสู่การวิเคราะห์ผลกระทบและจัดระดับ");
            return changeRequestMapper.toDto(saved);
        }
        cr.setInitialDecision(InitialDecision.REJECTED);
        cr.setRejectedStage(RejectedStage.INITIAL);
        cr.setStatus(ChangeStatus.REJECTED);
        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, ChangeStatus.REJECTED, currentUser,
                "พิจารณารับคำร้องเบื้องต้น: ไม่อนุมัติ เหตุผล: " + dto.getNote());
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
        List<ChangeRequest> result = new ArrayList<>();
        java.util.Set<UUID> seen = new java.util.HashSet<>();

        boolean isCM = hasRole(currentUser, Role.CHANGE_MANAGER);
        boolean isAdmin = hasRole(currentUser, Role.ADMIN);

        // SUBMITTED: รอ "ผู้อนุมัติคำร้อง" ของระบบนั้นพิจารณา (+ADMIN)
        // ถ้าระบบยังไม่ตั้งผู้อนุมัติ → ให้ System Owner ที่มอบหมาย / Change Manager / Admin
        addByStatus(result, seen, ChangeStatus.SUBMITTED,
                cr -> isAdmin || isRequestApprover(currentUser, cr)
                        || (!systemHasRequestApprovers(cr)
                            && (isCM || (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr)))));

        // SCREENING: รอวิเคราะห์ผลกระทบ & มอบหมาย — System Owner ที่ถูกมอบหมาย / Change Manager / Admin
        addByStatus(result, seen, ChangeStatus.SCREENING,
                cr -> (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr)) || isCM || isAdmin);

        // PENDING_REVIEW: รอ Change Manager ลงนามทบทวนผลวิเคราะห์
        addByStatus(result, seen, ChangeStatus.PENDING_REVIEW, cr -> isCM || isAdmin);

        // PENDING_APPROVAL: รอ Service Owner (Minor) หรือ CAB (Major/Emergency) พิจารณา
        addByStatus(result, seen, ChangeStatus.PENDING_APPROVAL, cr -> isApproverFor(cr, currentUser));

        // APPROVED / IN_PROGRESS: รอ Assignee ที่ถูกมอบหมายบันทึกผลการดำเนินงาน (ยกเว้น Standard ซึ่งมีคิวเฉพาะด้านล่าง)
        addByStatus(result, seen, ChangeStatus.APPROVED, cr -> !cr.isStandardPreApproved() && isAssignedTo(cr, currentUser));
        addByStatus(result, seen, ChangeStatus.IN_PROGRESS, cr -> !cr.isStandardPreApproved() && isAssignedTo(cr, currentUser));

        // EXECUTION_FAILED: รอ Assignee/System Owner(ที่ถูกมอบหมาย)/CM/Admin ตัดสินใจลองใหม่หรือปิด
        addByStatus(result, seen, ChangeStatus.EXECUTION_FAILED,
                cr -> isAssignedTo(cr, currentUser)
                        || (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))
                        || isCM || isAdmin);

        // MONITORING: รอ System Owner(ที่ถูกมอบหมาย)/Assignee บันทึกผลหรือปิดคำร้อง
        addByStatus(result, seen, ChangeStatus.MONITORING,
                cr -> (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))
                        || isAssignedTo(cr, currentUser) || isCM || isAdmin);

        // CLOSED_*: รอ Service Owner หรือ System Owner (ระบบ+ฝ่ายนั้น) ลงนามรับทราบ — เฉพาะที่ยังไม่ลงนาม
        // ยกเว้น Standard (ปิดด้วยการรับทราบแบบบันทึกแล้ว)
        addByStatus(result, seen, ChangeStatus.CLOSED_SUCCESS,
                cr -> !cr.isStandardPreApproved() && cr.getAcknowledgedBy() == null
                        && (isServiceOwnerOf(cr, currentUser)
                            || (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))));
        addByStatus(result, seen, ChangeStatus.CLOSED_FAILED,
                cr -> !cr.isStandardPreApproved() && cr.getAcknowledgedBy() == null
                        && (isServiceOwnerOf(cr, currentUser)
                            || (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))));

        // ----- Standard (Pre-Approved): คิวเฉพาะของแบบบันทึก ISMS-3FM-012 -----
        //  (ก) ผู้ร้องขอ (ผู้ดำเนินการ) เห็นเพื่อกรอก/ส่งแบบบันทึก
        //  (ข) System Owner สายตรง / Change Manager เห็นเมื่อรอรับทราบ
        UUID uid = currentUser.getId();
        for (ChangeRequest cr : changeRequestRepository.findByStatus(ChangeStatus.IN_PROGRESS)) {
            if (!cr.isStandardPreApproved()) {
                continue;
            }
            StandardChangeRecord rec = standardChangeRecordRepository
                    .findByChangeRequestChangeId(cr.getChangeId()).orElse(null);
            boolean ackPending = rec != null && rec.getRecordStatus() == StandardRecordStatus.AWAITING_ACK
                    && rec.getAckStatus() != StandardAckStatus.ACKNOWLEDGED;
            boolean requester = cr.getRequester() != null && cr.getRequester().getId().equals(uid);
            boolean canAck = (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))
                    || isCM;
            if ((requester || (ackPending && canAck)) && seen.add(cr.getChangeId())) {
                result.add(cr);
            }
        }

        return result.stream().map(cr -> {
            ChangeRequestResponseDto dto = changeRequestMapper.toDto(cr);
            if (cr.isStandardPreApproved()) {
                dto.setStandardPreApproved(true);
                StandardChangeRecord rec = standardChangeRecordRepository
                        .findByChangeRequestChangeId(cr.getChangeId()).orElse(null);
                if (rec != null) {
                    dto.setStandardRecordStatus(rec.getRecordStatus() != null ? rec.getRecordStatus().name() : null);
                }
            }
            return dto;
        }).toList();
    }

    /** เพิ่มคำร้องที่ตรงเงื่อนไขของ action ที่รออยู่ (กันรายการซ้ำด้วย changeId) */
    private void addByStatus(List<ChangeRequest> out, java.util.Set<UUID> seen, ChangeStatus status,
                             java.util.function.Predicate<ChangeRequest> actionable) {
        for (ChangeRequest cr : changeRequestRepository.findByStatus(status)) {
            if (actionable.test(cr) && seen.add(cr.getChangeId())) {
                out.add(cr);
            }
        }
    }

    /**
     * ผู้อนุมัติที่ถูกต้องของคำร้องนี้ (และผ่านการลงนามทบทวนแล้ว):
     * - Service Owner ของระบบนั้น (กรณี Minor/Standard)
     * - CAB (กรณี Major/Emergency — requiresCabApproval)
     * - System Owner ที่ถูกมอบหมาย "สายเดียวกับคำร้อง" (Hardware/Application) → กันส่งผิดฝั่ง
     * - Change Manager
     */
    private boolean isApproverFor(ChangeRequest cr, User user) {
        if (user == null) {
            return false;
        }
        // ADMIN อนุมัติได้ทุกคำร้อง
        if (hasRole(user, Role.ADMIN)) {
            return true;
        }
        // gate: ถ้ามีผลวิเคราะห์แต่ยังไม่ลงนามทบทวน → ยังอนุมัติไม่ได้
        boolean reviewed = impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())
                .map(ia -> ia.getReviewedBy() != null)
                .orElse(true);
        if (!reviewed) {
            return false;
        }
        if (hasRole(user, Role.CHANGE_MANAGER)) {
            return true;
        }
        // System Owner: ต้องเป็นสาย (ระบบ+changeCategory) ที่ตรงกับคำร้องเท่านั้น
        if (hasRole(user, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(user, cr)) {
            return true;
        }
        boolean requiresCab = Boolean.TRUE.equals(cr.getRequiresCabApproval());
        return requiresCab ? hasRole(user, Role.CAB) : isServiceOwnerOf(cr, user);
    }

    @Override
    public List<TrackingItemDto> getMyTracking(User currentUser) {
        UUID uid = currentUser.getId();

        // ADMIN: แสดงทุกคำร้องในระบบ (เพื่อเข้าไปแก้ไข/ดำเนินการได้ทุกคำร้อง)
        if (hasRole(currentUser, Role.ADMIN)) {
            return changeRequestRepository.findAll().stream()
                    .map(cr -> toTrackingDto(cr, java.util.Set.of("ADMIN"),
                            cr.getUpdatedAt() != null ? cr.getUpdatedAt() : cr.getCreatedAt()))
                    .sorted(java.util.Comparator.comparing(TrackingItemDto::getMyLastActionAt,
                            java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                    .toList();
        }

        java.util.LinkedHashMap<UUID, ChangeRequest> crs = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<UUID, java.util.LinkedHashSet<String>> roles = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<UUID, LocalDateTime> lastAt = new java.util.LinkedHashMap<>();

        // (ข) เคยถูกมอบหมายเป็นผู้รับผิดชอบ (ยังค้างหรือเสร็จแล้วก็ได้)
        for (ChangeRequest cr : changeRequestRepository.findByChangeRequestAssigneesUserId(uid)) {
            track(crs, roles, lastAt, cr, "ASSIGNEE", null);
        }

        // (ข) System Owner ที่ถูกมอบหมาย → ติดตาม CR ทุกโดเมนของระบบที่ตนดูแล
        java.util.List<UUID> assignedSystems = systemOwnerAssignmentService.assignedSystemIds(uid);
        if (assignedSystems != null && !assignedSystems.isEmpty()) {
            for (ChangeRequest cr : changeRequestRepository.findBySystemSystemIdIn(assignedSystems)) {
                track(crs, roles, lastAt, cr, "SYSTEM_OWNER", null);
            }
        }

        // (ก) เคยอนุมัติ/ไม่อนุมัติ
        for (Approvals a : approvalRepository.findByApproverId(uid)) {
            track(crs, roles, lastAt, a.getChangeRequest(), "APPROVER", a.getDecidedAt());
        }

        // (ก) เคยวิเคราะห์ผลกระทบ
        for (ImpactAnalyses ia : impactAnalysisRepository.findByAnalyzedById(uid)) {
            track(crs, roles, lastAt, ia.getChangeRequest(), "ANALYZER", ia.getAnalyzedAt());
        }

        // (ก) เคยลงนามทบทวนผลวิเคราะห์ (Change Manager)
        for (ImpactAnalyses ia : impactAnalysisRepository.findByReviewedById(uid)) {
            track(crs, roles, lastAt, ia.getChangeRequest(), "REVIEWER", ia.getReviewedAt());
        }

        // (ก) เคยบันทึกผลการดำเนินงาน
        for (ExecutionResults ex : executionResultRepository.findByExecutedById(uid)) {
            LocalDateTime at = ex.getExecutedAt() != null ? ex.getExecutedAt() : ex.getCreatedAt();
            track(crs, roles, lastAt, ex.getChangeRequest(), "EXECUTOR", at);
        }

        // (ก) เคยลงนามรับทราบผลการปิดคำร้อง
        for (ChangeRequest cr : changeRequestRepository.findByAcknowledgedById(uid)) {
            track(crs, roles, lastAt, cr, "ACKNOWLEDGER", cr.getAcknowledgedAt());
        }

        return crs.values().stream()
                .map(cr -> toTrackingDto(cr, roles.get(cr.getChangeId()), lastAt.get(cr.getChangeId())))
                .sorted(java.util.Comparator.comparing(TrackingItemDto::getMyLastActionAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .toList();
    }

    /** สะสมคำร้อง + บทบาทที่เคยมี + เวลาที่กระทำล่าสุด (กันซ้ำ) */
    private void track(java.util.Map<UUID, ChangeRequest> crs,
                       java.util.Map<UUID, java.util.LinkedHashSet<String>> roles,
                       java.util.Map<UUID, LocalDateTime> lastAt,
                       ChangeRequest cr, String role, LocalDateTime at) {
        if (cr == null) {
            return;
        }
        UUID id = cr.getChangeId();
        crs.putIfAbsent(id, cr);
        roles.computeIfAbsent(id, k -> new java.util.LinkedHashSet<>()).add(role);
        if (at != null) {
            lastAt.merge(id, at, (a, b) -> a.isAfter(b) ? a : b);
        }
    }

    private TrackingItemDto toTrackingDto(ChangeRequest cr, java.util.Set<String> myRoles, LocalDateTime lastActionAt) {
        TrackingItemDto dto = new TrackingItemDto();
        dto.setChangeId(cr.getChangeId());
        dto.setChangeCode(cr.getChangeCode());
        dto.setStatus(cr.getStatus());
        dto.setChangeType(cr.getChangeType());
        dto.setChangeCategory(cr.getChangeCategory());
        dto.setImpactLevel(cr.getImpactLevel());
        dto.setUrgency(cr.getSystemOwnerUrgency() != null ? cr.getSystemOwnerUrgency() : cr.getRequesterUrgency());
        dto.setSystemName(cr.getSystem() != null ? cr.getSystem().getName() : null);
        dto.setRequesterName(cr.getRequester() != null ? cr.getRequester().getFullName() : null);
        dto.setChangeDetails(cr.getChangeDetails());
        dto.setExpectedCompletionDate(cr.getExpectedCompletionData());
        dto.setCreatedAt(cr.getCreatedAt());
        dto.setMyRoles(myRoles == null ? List.of() : new ArrayList<>(myRoles));
        dto.setMyLastActionAt(lastActionAt);
        return dto;
    }

    /* ================= หน้า "รายงานย้อนหลัง / ออดิท" (read-only, ภาพรวมทั้งองค์กร) ================= */

    private static final List<ChangeStatus> AUDIT_ACTIVE = List.of(
            ChangeStatus.SUBMITTED, ChangeStatus.SCREENING, ChangeStatus.PENDING_REVIEW,
            ChangeStatus.PENDING_APPROVAL, ChangeStatus.APPROVED, ChangeStatus.IN_PROGRESS,
            ChangeStatus.EXECUTION_FAILED, ChangeStatus.MONITORING);
    private static final List<ChangeStatus> AUDIT_CLOSED = List.of(
            ChangeStatus.CLOSED_SUCCESS, ChangeStatus.CLOSED_FAILED);

    /** เข้าถึงรายงานย้อนหลังได้: System Owner / Change Manager / Service Owner / Assignee / Admin (ไม่รวม Requester) */
    @Override
    public boolean canAccessAudit(User user) {
        return user != null && (hasRole(user, Role.SYSTEM_OWNER) || hasRole(user, Role.CHANGE_MANAGER)
                || hasRole(user, Role.SERVICE_OWNER) || hasRole(user, Role.ASSIGNEE) || hasRole(user, Role.ADMIN));
    }

    private void requireAuditAccess(User user) {
        if (!canAccessAudit(user)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์เข้าถึงรายงานย้อนหลัง");
        }
    }

    @Override
    public boolean isAssignedSystemOwner(UUID changeRequestId, User user) {
        if (user == null || !hasRole(user, Role.SYSTEM_OWNER)) {
            return false;
        }
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElse(null);
        return cr != null && isAssignedToChangeRequest(user, cr);
    }

    /** สร้างเงื่อนไขกรอง (AND) จากตัวกรองของหน้ารายงานย้อนหลัง */
    private Specification<ChangeRequest> auditSpec(AuditFilterDto f) {
        AuditFilterDto filter = f == null ? new AuditFilterDto() : f;
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (filter.getFrom() != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getFrom().atStartOfDay()));
            }
            if (filter.getTo() != null) {
                ps.add(cb.lessThan(root.get("createdAt"), filter.getTo().plusDays(1).atStartOfDay()));
            }
            if (filter.getSystemIds() != null && !filter.getSystemIds().isEmpty()) {
                ps.add(root.get("system").get("systemId").in(filter.getSystemIds()));
            }
            if (Boolean.TRUE.equals(filter.getInScope())) {
                ps.add(cb.or(cb.equal(root.get("system").get("inScope"), true),
                             cb.isNull(root.get("system").get("inScope"))));
            } else if (Boolean.FALSE.equals(filter.getInScope())) {
                ps.add(cb.equal(root.get("system").get("inScope"), false));
            }
            if (filter.getStatuses() != null && !filter.getStatuses().isEmpty()) {
                ps.add(root.get("status").in(filter.getStatuses()));
            }
            if (filter.getChangeCategories() != null && !filter.getChangeCategories().isEmpty()) {
                ps.add(root.get("changeCategory").in(filter.getChangeCategories()));
            }
            if (filter.getUrgencies() != null && !filter.getUrgencies().isEmpty()) {
                // ความเร่งด่วนที่มีผลจริง: ใช้ค่าทางการของ System Owner ถ้ามี ไม่งั้น fallback ของผู้ยื่น
                ps.add(cb.or(
                        root.get("systemOwnerUrgency").in(filter.getUrgencies()),
                        cb.and(cb.isNull(root.get("systemOwnerUrgency")),
                               root.get("requesterUrgency").in(filter.getUrgencies()))));
            }
            if (filter.getImpactLevels() != null && !filter.getImpactLevels().isEmpty()) {
                ps.add(root.get("impactLevel").in(filter.getImpactLevels()));
            }
            if (filter.getQ() != null && !filter.getQ().isBlank()) {
                String like = "%" + filter.getQ().trim().toLowerCase() + "%";
                ps.add(cb.or(
                        cb.like(cb.lower(root.get("changeCode")), like),
                        cb.like(cb.lower(root.get("changeDetails")), like),
                        cb.like(cb.lower(root.get("changeReason")), like),
                        cb.like(cb.lower(root.get("requester").get("fullName")), like)));
            }
            return ps.isEmpty() ? cb.conjunction() : cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private Specification<ChangeRequest> statusInSpec(List<ChangeStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return (root, query, cb) -> cb.conjunction();
        }
        return (root, query, cb) -> root.get("status").in(statuses);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AuditItemDto> getAuditList(AuditFilterDto filter, Pageable pageable, User currentUser) {
        requireAuditAccess(currentUser);
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : Sort.by(Sort.Direction.DESC, "createdAt");
        Page<ChangeRequest> page = changeRequestRepository.findAll(auditSpec(filter),
                org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
        Map<UUID, LocalDateTime> closedAt = closedAtMap(page.getContent());
        return page.map(cr -> toAuditItem(cr, closedAt.get(cr.getChangeId())));
    }

    /** วันที่ปิดล่าสุดของแต่ละคำร้อง (ดึงครั้งเดียวต่อหน้า กัน N+1) */
    private Map<UUID, LocalDateTime> closedAtMap(List<ChangeRequest> crs) {
        if (crs.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = crs.stream().map(ChangeRequest::getChangeId).toList();
        Map<UUID, LocalDateTime> map = new LinkedHashMap<>();
        for (Object[] row : statusHistoryRepository.findClosedAtByChangeIds(ids, AUDIT_CLOSED)) {
            map.put((UUID) row[0], (LocalDateTime) row[1]);
        }
        return map;
    }

    private AuditItemDto toAuditItem(ChangeRequest cr, LocalDateTime closedAt) {
        AuditItemDto dto = new AuditItemDto();
        dto.setChangeId(cr.getChangeId());
        dto.setChangeCode(cr.getChangeCode());
        dto.setTitle(cr.getChangeDetails());
        dto.setSystemName(cr.getSystem() != null ? cr.getSystem().getName() : null);
        dto.setSystemInScope(cr.getSystem() != null ? cr.getSystem().getInScope() : null);
        dto.setStatus(cr.getStatus());
        dto.setUrgency(cr.getSystemOwnerUrgency() != null ? cr.getSystemOwnerUrgency() : cr.getRequesterUrgency());
        dto.setImpactLevel(cr.getImpactLevel());
        dto.setChangeType(cr.getChangeType());
        dto.setChangeCategory(cr.getChangeCategory());
        dto.setRequesterName(cr.getRequester() != null ? cr.getRequester().getFullName() : null);
        dto.setCreatedAt(cr.getCreatedAt());
        dto.setSubmittedAt(cr.getSubmittedAt());
        dto.setClosedAt(closedAt);
        List<String> names = new ArrayList<>();
        if (cr.getChangeRequestAssignees() != null) {
            for (ChangeRequestAssignee a : cr.getChangeRequestAssignees()) {
                if (a.getUser() != null) {
                    names.add(a.getUser().getFullName());
                }
            }
        }
        dto.setAssigneeNames(names);
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditGroupDto> getAuditGroups(AuditFilterDto filter, String groupBy, User currentUser) {
        requireAuditAccess(currentUser);
        List<ChangeRequest> all = changeRequestRepository.findAll(auditSpec(filter), Sort.by(Sort.Direction.DESC, "createdAt"));
        boolean byMonth = "month".equalsIgnoreCase(groupBy);
        Map<String, AuditGroupDto> groups = new LinkedHashMap<>();
        for (ChangeRequest cr : all) {
            String key;
            String label;
            if (byMonth) {
                LocalDateTime d = cr.getCreatedAt();
                key = d != null ? YearMonth.from(d).toString() : "unknown";
                label = d != null ? (d.getMonthValue() + "/" + d.getYear()) : "ไม่ระบุ";
            } else {
                key = cr.getSystem() != null ? cr.getSystem().getSystemId().toString() : "none";
                label = cr.getSystem() != null ? cr.getSystem().getName() : "ไม่ระบุระบบ";
            }
            AuditGroupDto g = groups.get(key);
            if (g == null) {
                groups.put(key, new AuditGroupDto(key, label, 1L));
            } else {
                g.setCount(g.getCount() + 1);
            }
        }
        return new ArrayList<>(groups.values());
    }

    @Override
    @Transactional(readOnly = true)
    public AuditSummaryDto getAuditSummary(AuditFilterDto filter, User currentUser) {
        requireAuditAccess(currentUser);
        Specification<ChangeRequest> spec = auditSpec(filter);
        AuditSummaryDto s = new AuditSummaryDto();
        s.setTotal(changeRequestRepository.count(spec));
        s.setDraft(changeRequestRepository.count(spec.and(statusInSpec(List.of(ChangeStatus.DRAFT)))));
        s.setInProgress(changeRequestRepository.count(spec.and(statusInSpec(AUDIT_ACTIVE))));
        s.setClosedSuccess(changeRequestRepository.count(spec.and(statusInSpec(List.of(ChangeStatus.CLOSED_SUCCESS)))));
        s.setClosedFailed(changeRequestRepository.count(spec.and(statusInSpec(List.of(ChangeStatus.CLOSED_FAILED)))));
        s.setRejected(changeRequestRepository.count(spec.and(statusInSpec(List.of(ChangeStatus.REJECTED)))));
        s.setCancelled(changeRequestRepository.count(spec.and(statusInSpec(List.of(ChangeStatus.CANCELLED)))));

        // เปรียบเทียบกับช่วงก่อนหน้า (เฉพาะเมื่อเลือกช่วงวันที่ครบทั้ง from/to)
        if (filter != null && filter.getFrom() != null && filter.getTo() != null) {
            long days = java.time.temporal.ChronoUnit.DAYS.between(filter.getFrom(), filter.getTo()) + 1;
            LocalDate prevTo = filter.getFrom().minusDays(1);
            LocalDate prevFrom = prevTo.minusDays(days - 1);
            AuditFilterDto prev = copyFilterWithRange(filter, prevFrom, prevTo);
            s.setPrevFrom(prevFrom);
            s.setPrevTo(prevTo);
            s.setPrevTotal(changeRequestRepository.count(auditSpec(prev)));
        }
        return s;
    }

    private AuditFilterDto copyFilterWithRange(AuditFilterDto f, LocalDate from, LocalDate to) {
        AuditFilterDto c = new AuditFilterDto();
        c.setFrom(from);
        c.setTo(to);
        c.setSystemIds(f.getSystemIds());
        c.setStatuses(f.getStatuses());
        c.setChangeCategories(f.getChangeCategories());
        c.setUrgencies(f.getUrgencies());
        c.setImpactLevels(f.getImpactLevels());
        c.setQ(f.getQ());
        return c;
    }

    @Override
    @Transactional(readOnly = true)
    public AuditPreviewDto getAuditPreview(UUID id, User currentUser) {
        requireAuditAccess(currentUser);
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        AuditPreviewDto dto = new AuditPreviewDto();
        dto.setChangeId(cr.getChangeId());
        dto.setChangeCode(cr.getChangeCode());
        dto.setChangeDetails(cr.getChangeDetails());
        dto.setChangeReason(cr.getChangeReason());
        dto.setSystemName(cr.getSystem() != null ? cr.getSystem().getName() : null);
        dto.setStatus(cr.getStatus());
        dto.setUrgency(cr.getSystemOwnerUrgency() != null ? cr.getSystemOwnerUrgency() : cr.getRequesterUrgency());
        dto.setImpactLevel(cr.getImpactLevel());
        dto.setChangeType(cr.getChangeType());
        dto.setRequesterName(cr.getRequester() != null ? cr.getRequester().getFullName() : null);
        dto.setCreatedAt(cr.getCreatedAt());
        dto.setSubmittedAt(cr.getSubmittedAt());
        dto.setExpectedCompletionDate(cr.getExpectedCompletionData());
        List<String> names = new ArrayList<>();
        if (cr.getChangeRequestAssignees() != null) {
            for (ChangeRequestAssignee a : cr.getChangeRequestAssignees()) {
                if (a.getUser() != null) {
                    names.add(a.getUser().getFullName());
                }
            }
        }
        dto.setAssigneeNames(names);
        List<AuditPreviewDto.TimelineItem> timeline = new ArrayList<>();
        for (StatusHistory h : statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr)) {
            AuditPreviewDto.TimelineItem t = new AuditPreviewDto.TimelineItem();
            t.setStatus(h.getNewStatus());
            t.setChangedByName(h.getChangedBy() != null ? h.getChangedBy().getFullName() : null);
            t.setChangedAt(h.getChangedAt());
            t.setNote(h.getNote());
            timeline.add(t);
        }
        dto.setTimeline(timeline);
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditItemDto> getAllAuditItems(AuditFilterDto filter, User currentUser) {
        requireAuditAccess(currentUser);
        List<ChangeRequest> all = changeRequestRepository.findAll(auditSpec(filter), Sort.by(Sort.Direction.DESC, "createdAt"));
        Map<UUID, LocalDateTime> closedAt = closedAtMap(all);
        List<AuditItemDto> out = new ArrayList<>();
        for (ChangeRequest cr : all) {
            out.add(toAuditItem(cr, closedAt.get(cr.getChangeId())));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditExportRow> getAuditExportRows(AuditFilterDto filter, User currentUser) {
        requireAuditAccess(currentUser);
        List<ChangeRequest> all = changeRequestRepository.findAll(auditSpec(filter), Sort.by(Sort.Direction.DESC, "createdAt"));
        Map<UUID, LocalDateTime> closedAt = closedAtMap(all);
        List<AuditExportRow> out = new ArrayList<>();
        for (ChangeRequest cr : all) {
            out.add(toExportRow(cr, closedAt.get(cr.getChangeId())));
        }
        return out;
    }

    private AuditExportRow toExportRow(ChangeRequest cr, LocalDateTime closedAt) {
        AuditExportRow r = new AuditExportRow();
        r.setChangeCode(cr.getChangeCode());
        r.setIncidentId(cr.getIncidentId());
        r.setTitle(cr.getChangeDetails());
        r.setChangeReason(cr.getChangeReason());
        r.setSystemName(cr.getSystem() != null ? cr.getSystem().getName() : null);
        r.setSystemInScope(cr.getSystem() != null ? cr.getSystem().getInScope() : null);
        r.setStatus(cr.getStatus());
        r.setChangeType(cr.getChangeType());
        r.setChangeCategory(cr.getChangeCategory());
        r.setUrgency(cr.getSystemOwnerUrgency() != null ? cr.getSystemOwnerUrgency() : cr.getRequesterUrgency());
        r.setImpactLevel(cr.getImpactLevel());
        r.setRequesterName(cr.getRequester() != null ? cr.getRequester().getFullName() : null);
        r.setCreatedAt(cr.getCreatedAt());
        r.setSubmittedAt(cr.getSubmittedAt());
        r.setExpectedCompletionDate(cr.getExpectedCompletionData());
        r.setClosedAt(closedAt);

        // เวลาจัดประเภทเสร็จ = transition แรกที่เข้าสู่ SCREENING (ใช้ทำ bottleneck)
        if (cr.getStatusHistories() != null) {
            LocalDateTime classified = null;
            for (StatusHistory h : cr.getStatusHistories()) {
                if (h.getNewStatus() == ChangeStatus.SCREENING && h.getChangedAt() != null
                        && (classified == null || h.getChangedAt().isBefore(classified))) {
                    classified = h.getChangedAt();
                }
            }
            r.setClassifiedAt(classified);
        }

        List<String> names = new ArrayList<>();
        if (cr.getChangeRequestAssignees() != null) {
            for (ChangeRequestAssignee a : cr.getChangeRequestAssignees()) {
                if (a.getUser() != null) {
                    names.add(a.getUser().getFullName());
                }
            }
        }
        r.setAssigneeNames(String.join(", ", names));

        ImpactAnalyses ia = cr.getImpactAnalysis();
        if (ia != null) {
            r.setAnalyzedByName(ia.getAnalyzedBy() != null ? ia.getAnalyzedBy().getFullName() : null);
            r.setAnalyzedAt(ia.getAnalyzedAt());
            r.setReviewedByName(ia.getReviewedBy() != null ? ia.getReviewedBy().getFullName() : null);
            r.setReviewedAt(ia.getReviewedAt());
            r.setReviewNote(ia.getReviewNote());
        }

        List<String> apps = new ArrayList<>();
        LocalDateTime approved = null;
        if (cr.getApprovals() != null) {
            for (Approvals ap : cr.getApprovals()) {
                String who = ap.getApprover() != null ? ap.getApprover().getFullName() : "—";
                String dec = ap.getDecision() != null ? ap.getDecision().name() : "—";
                apps.add(who + " (" + dec + (ap.getDecidedAt() != null ? " · " + ap.getDecidedAt().toLocalDate() : "") + ")");
                if (ap.getDecision() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision.APPROVED
                        && ap.getDecidedAt() != null
                        && (approved == null || ap.getDecidedAt().isAfter(approved))) {
                    approved = ap.getDecidedAt();
                }
            }
        }
        r.setApprovalSummary(String.join("; ", apps));
        r.setApprovedAt(approved);

        if (cr.getExecutionResults() != null && !cr.getExecutionResults().isEmpty()) {
            ExecutionResults last = cr.getExecutionResults().stream()
                    .max(java.util.Comparator.comparing(e -> e.getExecutedAt() != null ? e.getExecutedAt() : LocalDateTime.MIN))
                    .orElse(null);
            if (last != null) {
                r.setExecutedByName(last.getExecutedBy() != null ? last.getExecutedBy().getFullName() : null);
                r.setExecutedAt(last.getExecutedAt());
            }
        }
        r.setAcknowledgedByName(cr.getAcknowledgedBy() != null ? cr.getAcknowledgedBy().getFullName() : null);
        r.setAcknowledgedAt(cr.getAcknowledgedAt());
        return r;
    }

    @Override
    public ImpactAnalysisResponseDto submitImpactAnalysis(UUID changeRequestId, ImpactAnalysisDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId).orElseThrow(()-> new RuntimeException("ไม่พบคำร้องนี้"));

        if(!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.SCREENING && cr.getStatus() != ChangeStatus.PENDING_REVIEW){
            throw new IllegalStateException("คำร้องนี้ต้องถูกจัดประเภทก่อนจึงจะวิเคราะห์ผลกระทบได้");
        }
        requireSystemOwner(cr, currentUser);

        // รวมผู้รับผิดชอบที่ส่งมาใหม่ (ถ้ามี)
        java.util.LinkedHashMap<UUID, String> requested = new java.util.LinkedHashMap<>();
        if (dto.getAssignees() != null) {
            for (AssignAssigneeDto.AssigneeItem item : dto.getAssignees()) {
                if (item != null && item.getAssigneeId() != null) {
                    requested.put(item.getAssigneeId(), item.getDuty());
                }
            }
        }

        // D4: ต้องมีผู้รับผิดชอบอย่างน้อย 1 คน (ส่งมาใหม่ หรือมีอยู่เดิม) ก่อนส่งให้ CM ลงนาม — กันคำร้องค้างที่ไม่มีใครดำเนินการได้
        boolean hasAnyAssignee = !requested.isEmpty()
                || changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId()).stream()
                        .anyMatch(a -> a.getUser() != null);
        if (!hasAnyAssignee) {
            throw new IllegalStateException("ต้องมอบหมายผู้รับผิดชอบ (Assignee) อย่างน้อย 1 คนก่อนส่งต่อให้ Change Manager ลงนามทบทวน");
        }

        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).orElse(new ImpactAnalyses());

        impact.setChangeRequest(cr);
        impact.setSystemCategory(dto.getSystemCategory());
        impact.setAffectedSystems(dto.getAffectSystems());
        impact.setRisks(dto.getRisks());
        impact.setMitigationMeasures(dto.getMitigationMeasures());
        impact.setHasBackupPlan(dto.getHasBackupPlan());
        impact.setHasChangePlan(dto.getHasChangePlan());
        impact.setHasRollbackPlan(dto.getHasRollBackPlan());
        impact.setChangePlanDetail(dto.getChanePlanDetail());
        impact.setRollbackPlanDetail(dto.getRollbackPlanDetail());
        impact.setBackupDetail(dto.getBackupDetail());
        impact.setOtherDetail(dto.getOtherDetail());
        // ล็อกการลงนามวิเคราะห์: เก็บ "ผู้ลงนามคนแรก" และ analyzedAt (ตั้งครั้งเดียวตอนสร้าง) — แก้ไขภายหลังไม่เปลี่ยนผู้ลงนาม/วันที่
        if (impact.getImpactId() == null) {
            impact.setAnalyzedBy(currentUser);
        }

        ImpactAnalyses saved = impactAnalysisRepository.save(impact);

        // มอบหมายผู้รับผิดชอบ (ถ้าส่งมา) — System Owner ทำพร้อมกับผลวิเคราะห์ในขั้นตอนนี้
        if (!requested.isEmpty()) {
            applyAssignees(cr, requested, currentUser);
        }

        // บันทึกผล "จัดระดับความเร่งด่วน/ผลกระทบ" ที่ System Owner เลือกในขั้นนี้ (ยุบรวมมาจากขั้น classify เดิม)
        if (dto.getImpactLevel() != null) {
            cr.setImpactLevel(dto.getImpactLevel());
        }
        if (dto.getUrgency() != null) {
            cr.setSystemOwnerUrgency(dto.getUrgency());
        }
        // หมายเหตุ: ประเภทการเปลี่ยนแปลง (Major/Minor/Emergency) ให้ Change Manager เลือกตอนลงนามทบทวน (ข้อ 5)

        // บันทึกผลกระทบ + มอบหมายเสร็จ → ส่งให้ Change Manager ลงนามทบทวน (PENDING_REVIEW)
        // แต่ถ้าเป็น ADMIN ที่กด "แก้ไขข้อมูล" (keepStatus) → บันทึกโดยไม่เปลี่ยนสถานะ
        boolean impactKeepStatus = Boolean.TRUE.equals(dto.getKeepStatus()) && hasRole(currentUser, Role.ADMIN);
        if (!impactKeepStatus) {
            ChangeStatus oldStatus = cr.getStatus();
            cr.setStatus(ChangeStatus.PENDING_REVIEW);
            ChangeRequest savedCr = changeRequestRepository.save(cr);
            if (oldStatus != ChangeStatus.PENDING_REVIEW) {
                statusHistoryService.record(savedCr, oldStatus, ChangeStatus.PENDING_REVIEW, currentUser,
                        requested.isEmpty() ? "ส่งผลวิเคราะห์ผลกระทบให้ Change Manager ลงนามทบทวน"
                                : "วิเคราะห์ผลกระทบและมอบหมายผู้รับผิดชอบ " + requested.size()
                                        + " คน — ส่งให้ Change Manager ลงนามทบทวน");
            }
        } else {
            changeRequestRepository.save(cr);
        }

        return impactAnalysisMapper.toDto(saved);
    }

    @Override
    public ImpactAnalysisResponseDto getImpactAnalysis(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }
        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId).orElseThrow(()-> new RuntimeException("ยังไม่มีการวิเคราหะ์ผลกระทบสำหรับคำร้องนี้"));
        return impactAnalysisMapper.toDto(impact);
    }

    @Override
    public ImpactAnalysisResponseDto reviewImpactAnalysis(UUID changeRequestId, ReviewImpactAnalysisDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        // อนุญาตเฉพาะ Change Manager (และ ADMIN)
        if (!hasRole(currentUser, Role.CHANGE_MANAGER) && !hasRole(currentUser, Role.ADMIN)) {
            throw new AccessDeniedException("เฉพาะ Change Manager เท่านั้นที่ลงนามทบทวนผลการวิเคราะห์ได้");
        }

        // บังคับลำดับขั้นตอน: ลงนามทบทวนได้เฉพาะเมื่อผ่านการวิเคราะห์ผลกระทบ + มอบหมายผู้รับผิดชอบแล้ว (สถานะ PENDING_REVIEW)
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.PENDING_REVIEW) {
            throw new IllegalStateException("ลงนามทบทวนได้เฉพาะเมื่อคำร้องอยู่ในสถานะ 'รอทบทวนผลวิเคราะห์' (ต้องผ่านการวิเคราะห์ผลกระทบและมอบหมายผู้รับผิดชอบก่อน)");
        }

        ImpactAnalyses impact = impactAnalysisRepository.findByChangeRequestChangeId(changeRequestId)
                .orElseThrow(() -> new IllegalStateException("ยังไม่มีการวิเคราะห์ผลกระทบสำหรับคำร้องนี้"));

        // gating: ถ้าระบุว่ามีแผน ต้องมีไฟล์แนบก่อนให้ Change Manager ลงนาม
        if (impact.isHasChangePlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategoryIn(
                        changeRequestId, List.of(AttachmentCategory.CHANGE_PLAN, AttachmentCategory.IMPACT_ANALYSIS))) {
            throw new IllegalStateException("ต้องแนบเอกสารแผนการดำเนินการ (Change Plan) ก่อนให้ Change Manager ลงนาม");
        }
        if (impact.isHasRollbackPlan()
                && !attachmentRepository.existsByChangeRequestChangeIdAndCategory(changeRequestId, AttachmentCategory.ROLLBACK_PLAN)) {
            throw new IllegalStateException("ต้องแนบเอกสารแผนกู้คืนระบบ (Roll Back Plan) ก่อนให้ Change Manager ลงนาม");
        }

        // Change Manager ต้องเลือก "ประเภทการเปลี่ยนแปลง" พร้อมลงนาม (บังคับ) — จุดแยกเส้นทางเดียวของระบบ
        ChangeType changeType = dto == null ? null : dto.getChangeType();
        if (changeType == null) {
            throw new IllegalStateException("กรุณาเลือกประเภทการเปลี่ยนแปลง (Major/Minor/Emergency) ก่อนลงนามทบทวน");
        }
        if (changeType == ChangeType.STANDARD) {
            throw new IllegalStateException("ขั้นลงนามทบทวนเลือกได้เฉพาะ Minor / Major / Emergency เท่านั้น (Standard ไม่เข้าขั้นนี้)");
        }

        // ล็อกการลงนามทบทวนของ Change Manager: ตั้งครั้งแรกเท่านั้น — แก้ไขภายหลัง (รวม admin) ไม่เปลี่ยนผู้ลงนาม/วันที่/หมายเหตุ
        if (impact.getReviewedBy() == null) {
            impact.setReviewedBy(currentUser);
            impact.setReviewedAt(LocalDateTime.now());
            impact.setReviewNote(dto.getReviewNote());
        }
        ImpactAnalyses saved = impactAnalysisRepository.save(impact);

        // บันทึกประเภทการเปลี่ยนแปลง + แยกเส้นทางตามประเภท (จุดแยกเส้นทางเดียวของระบบ)
        cr.setChangeType(changeType);
        // กำหนด "คำนำหน้ารหัส" ตามที่ CM เลือก (CHI/CHS/CHN/CHM) — ต่อกับรหัส REF เดิม (คงเลขรันรายเดือนเดิม)
        ChangeCodePrefix codePrefix = dto.getCodePrefix();
        if (codePrefix == null || codePrefix == ChangeCodePrefix.REF || codePrefix == ChangeCodePrefix.STD) {
            throw new IllegalStateException("กรุณาเลือกคำนำหน้ารหัสคำร้อง (CHI/CHS/CHN/CHM)");
        }
        cr.setCodePrefix(codePrefix);
        if (cr.getChangeCode() != null && cr.getChangeCode().length() >= 4) {
            cr.setChangeCode(codePrefix.name() + cr.getChangeCode().substring(3));
        }
        if (cr.getMonthlyReportCode() != null && cr.getMonthlyReportCode().length() >= 4) {
            cr.setMonthlyReportCode(codePrefix.name() + cr.getMonthlyReportCode().substring(3));
        }
        boolean major = changeType == ChangeType.MAJOR;
        boolean emergency = changeType == ChangeType.EMERGENCY;
        cr.setRequiresCabApproval(major);

        ChangeStatus from = cr.getStatus();
        ChangeStatus next = major ? majorChangeWorkflow.initialStatus()
                : emergency ? emergencyChangeWorkflow.initialStatus()
                : ChangeStatus.PENDING_APPROVAL;
        cr.setStatus(next);
        ChangeRequest savedCr = changeRequestRepository.save(cr);
        String note;
        if (major) {
            note = "Change Manager ลงนามทบทวน + จัดประเภท Major (ISMS-3FM-011) — เริ่มขั้นตอน CAB";
        } else if (emergency) {
            note = "Change Manager ลงนามทบทวน + จัดประเภท Emergency (ISMS 2569-V1.0) — เริ่มขั้นตอน Emergency";
        } else {
            note = "Change Manager ลงนามทบทวนผลการวิเคราะห์ — ส่งเข้าสู่การอนุมัติ (Service Owner)";
        }
        statusHistoryService.record(savedCr, from, next, currentUser, note);

        return impactAnalysisMapper.toDto(saved);
    }

    @Override
    public List<StatusHistoryResponseDto> getStatusHistory(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }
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

        // มอบหมายได้โดย System Owner ของระบบ (หรือ CM/Admin)
        // NOTE (ออกแบบใหม่): System Owner มอบหมายผู้รับผิดชอบพร้อมกับวิเคราะห์ผลกระทบ
        //       ส่วน Service Owner มีหน้าที่เฉพาะ "อนุมัติ" (decide)
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.SCREENING && cr.getStatus() != ChangeStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("คำร้องนี้ต้องอยู่ในขั้นจัดประเภท/รออนุมัติก่อนจึงจะมอบหมายผู้รับผิดชอบได้");
        }
        requireSystemOwner(cr, currentUser);

        java.util.LinkedHashMap<UUID, String> requested = new java.util.LinkedHashMap<>();
        if (dto.getAssigneeId() != null) {
            for (UUID uid : dto.getAssigneeId()) requested.put(uid, null);
        }
        if (dto.getAssignees() != null) {
            for (AssignAssigneeDto.AssigneeItem item : dto.getAssignees()) {
                if (item != null && item.getAssigneeId() != null) requested.put(item.getAssigneeId(), item.getDuty());
            }
        }
        if (requested.isEmpty()) {
            throw new IllegalArgumentException("กรุณาระบุผู้รับผิดชอบอย่างน้อย 1 คน");
        }

        applyAssignees(cr, requested, currentUser);

        ChangeStatus oldStatus = cr.getStatus();
        // มอบหมายตอน SCREENING → ส่งให้ CM ลงนามทบทวน (PENDING_REVIEW); ตอน PENDING_APPROVAL (แก้มอบหมาย) → คงสถานะเดิม
        // (เดิมตั้ง PENDING_APPROVAL เสมอ ทำให้ข้ามขั้นลงนามทบทวนไปเลย)
        ChangeStatus next = (oldStatus == ChangeStatus.SCREENING)
                ? ChangeStatus.PENDING_REVIEW : ChangeStatus.PENDING_APPROVAL;
        cr.setStatus(next);
        ChangeRequest saved = changeRequestRepository.save(cr);
        if (oldStatus != next) {
            statusHistoryService.record(saved, oldStatus, next, currentUser,
                    "มอบหมายงานให้ " + requested.size() + " คน — ส่งให้ Change Manager ลงนามทบทวน");
        }
        return changeRequestMapper.toDto(saved);
    }

    /** มอบหมายผู้รับผิดชอบ (ใช้ร่วมกันทั้ง submitImpactAnalysis และ assignAssignee) */
    private void applyAssignees(ChangeRequest cr, java.util.Map<UUID, String> requested, User currentUser) {
        // โหลดผู้ใช้ทั้งหมดครั้งเดียว + assignment เดิมครั้งเดียว (แทนการ query ในลูป)
        java.util.Map<UUID, User> usersById = userRepository.findAllById(requested.keySet()).stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, u -> u));
        java.util.Map<UUID, ChangeRequestAssignee> existingByUserId = changeRequestAssigneeRepository
                .findByChangeRequestChangeId(cr.getChangeId()).stream()
                .filter(a -> a.getUser() != null)
                .collect(java.util.stream.Collectors.toMap(a -> a.getUser().getId(), a -> a, (x, y) -> x));

        for (java.util.Map.Entry<UUID, String> e : requested.entrySet()) {
            User assignee = usersById.get(e.getKey());
            if (assignee == null) {
                throw new RuntimeException("ไม่พบผู้ใช้งาน");
            }
            boolean hasAssigneeRole = assignee.getRoles().stream().anyMatch(r -> r.getRole() == Role.ASSIGNEE);
            if (!hasAssigneeRole) {
                throw new IllegalStateException("ผู้ใชงาน" + assignee.getFullName() + " ไม่มีสิทธิ์ ASSIGNEE");
            }

            // กัน assign ซ้ำ: ถ้ามีอยู่แล้วให้อัปเดต duty แทนการสร้างแถวใหม่
            ChangeRequestAssignee link = existingByUserId.getOrDefault(e.getKey(), new ChangeRequestAssignee());
            link.setChangeRequest(cr);
            link.setUser(assignee);
            link.setAssignedBy(currentUser.getFullName());
            if (e.getValue() != null) {
                link.setDuty(e.getValue());
            }
            changeRequestAssigneeRepository.save(link);
        }

        // sync: ลบผู้รับผิดชอบที่ถูกนำออกจากรายการใหม่ (เช่น ลดจาก 2 คนเหลือ 1 คน)
        for (ChangeRequestAssignee link : existingByUserId.values()) {
            if (link.getUser() != null && !requested.containsKey(link.getUser().getId())) {
                changeRequestAssigneeRepository.delete(link);
            }
        }
    }

    @Override
    public ApprovalResponseDto decide(UUID id, ApprovalDecisionDto dto, User currentUser) {

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // NOTE (ออกแบบใหม่): System Owner วิเคราะห์ผลกระทบ + มอบหมาย ก่อน แล้ว Service Owner จึงอนุมัติในขั้นนี้
        if(!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.PENDING_APPROVAL){
            throw new IllegalStateException("คำร้องนี้ต้องมอบหมายผู้รับผิดชอบก่อน");
        }

        // ต้องให้ Change Manager ลงนามทบทวนผลการวิเคราะห์ก่อนอนุมัติ
        ImpactAnalyses reviewedImpact = impactAnalysisRepository.findByChangeRequestChangeId(id).orElse(null);
        if (!hasRole(currentUser, Role.ADMIN) && reviewedImpact != null && reviewedImpact.getReviewedBy() == null) {
            throw new IllegalStateException("ต้องให้ Change Manager ลงนามทบทวนผลการวิเคราะห์ก่อนอนุมัติ");
        }

        if ( dto.getDecision() == ApprovalDecision.REJECTED &&
                (dto.getReason() == null || dto.getReason().isBlank())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลในการไม่อนุมัติ");
        }

        // ตรวจสิทธิ์อนุมัติ: Service Owner (Minor) / CAB (Major-Emergency) / System Owner สายที่ตรงกับคำร้อง / Change Manager
        if (!isApproverFor(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์อนุมัติคำร้องนี้ (ต้องเป็น Service Owner/CAB หรือ System Owner ของสายที่ตรงกับคำร้อง หรือ Change Manager)");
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
        if (newStatus == ChangeStatus.REJECTED) {
            cr.setRejectedStage(RejectedStage.APPROVAL);
        }
        changeRequestRepository.save(cr);

        String approverLabel = hasRole(currentUser, Role.CAB) ? "CAB"
                : hasRole(currentUser, Role.CHANGE_MANAGER) ? "Change Manager"
                : hasRole(currentUser, Role.SYSTEM_OWNER) ? "System Owner"
                : "Service Owner";
        String note = (dto.getDecision() == ApprovalDecision.APPROVED)
                ? approverLabel + " อนุมัติคำร้อง"
                : approverLabel + " ไม่อนุมัติคำร้อง เหตุผล: " + dto.getReason();
        statusHistoryService.record(cr, oldStatus, newStatus, currentUser, note);

        return approvalMapper.toDto(savedApproval);

    }

    @Override
    public List<ApprovalResponseDto> getApprovalHistory(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }

        return approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(id)
                .stream()
                .map(approvalMapper::toDto)
                .toList();
    }

    @Override
    public ExecutionResultResponseDto submitExecutionResult(UUID id, ExecutionResultDto dto, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // บันทึก/แก้ไขผลการดำเนินงานได้ "ตราบใดที่ยังไม่ปิดคำร้อง"
        boolean closedStatus = cr.getStatus() == ChangeStatus.CLOSED_SUCCESS
                || cr.getStatus() == ChangeStatus.CLOSED_FAILED
                || cr.getStatus() == ChangeStatus.REJECTED
                || cr.getStatus() == ChangeStatus.CANCELLED;
        if (!hasRole(currentUser, Role.ADMIN) && closedStatus) {
            throw new IllegalStateException("คำร้องถูกปิดแล้ว ไม่สามารถแก้ไขผลการดำเนินงานได้");
        }

        // อนุญาตบันทึกผลเฉพาะช่วง "หลังอนุมัติ" เท่านั้น — กันบันทึกผลข้ามขั้น CM ลงนามทบทวน/อนุมัติ (ยกเว้น ADMIN)
        ChangeStatus stExec = cr.getStatus();
        boolean executionAllowed = stExec == ChangeStatus.APPROVED || stExec == ChangeStatus.IN_PROGRESS
                || stExec == ChangeStatus.MONITORING || stExec == ChangeStatus.EXECUTION_FAILED;
        if (!hasRole(currentUser, Role.ADMIN) && !executionAllowed) {
            throw new IllegalStateException("ยังไม่ถึงขั้นบันทึกผลการดำเนินงาน (ต้องผ่าน CM ลงนามทบทวน + การอนุมัติก่อน)");
        }

        // เช็กว่าคนที่ส่งผลมา คือ Assignee ที่ถูกมอบหมายจริงไหม
        // ต้องเทียบ "user id" ของผู้ถูกมอบหมาย (a.getUser().getId()) ไม่ใช่ id ของแถวมอบหมาย (a.getAssigneeId())
        List<ChangeRequestAssignee> assignees = changeRequestAssigneeRepository.findByChangeRequestChangeId(id);

        boolean isAssigned = assignees.stream()
                .anyMatch(a -> a.getUser() != null && Objects.equals(a.getUser().getId(), currentUser.getId()));

        if (!isAssigned && !hasRole(currentUser, Role.ADMIN)) {
            throw new IllegalStateException("คุณไม่ได้รับมอบหมายให้ดำเนินการคำร้องนี้");
        }

        // ถ้าไม่สำเร็จ ต้องระบุเหตุผล
        boolean success = Boolean.TRUE.equals(dto.getSuccess());
        if (!success && (dto.getFailureReason() == null || dto.getFailureReason().isBlank())) {
            throw new IllegalArgumentException("กรุณาระบุสาเหตุที่ดำเนินการไม่สำเร็จ");
        }

        // save
        TestFields ownerTest = resolveTest(" (เจ้าของระบบ)", dto.getTestByOwnerPerformed(),
                dto.getTestByOwnerTestResult(), dto.getTestByOwnerTesterName(),
                dto.getTestByOwnerTestDate(), dto.getTestByOwnerCondition());
        TestFields userTest = resolveTest(" (ผู้ใช้)", dto.getTestByUserPerformed(),
                dto.getTestByUserTestResult(), dto.getTestByUserTesterName(),
                dto.getTestByUserTestDate(), dto.getTestByUserCondition());
        TestFields securityTest = resolveTest(" (Security)", dto.getTestSecurityPerformed(),
                dto.getTestSecurityTestResult(), dto.getTestSecurityTesterName(),
                dto.getTestSecurityTestDate(), dto.getTestSecurityCondition());

        ExecutionResults results = new ExecutionResults();
        results.setChangeRequest(cr);
        results.setExecutedBy(currentUser);
        results.setSuccess(success);
        results.setFailureReason(dto.getFailureReason());
        results.setRollbackPerformed(dto.getRollbackPerformed());
        results.setRollbackNotes(dto.getRollbackNotes());
        results.setExecutionDate(dto.getExecutionDate());

        results.setTestByOwnerPerformed(ownerTest.performed());
        results.setTestByOwnerTestResult(ownerTest.result());
        results.setTestByOwnerTesterName(ownerTest.tester());
        results.setTestByOwnerDate(ownerTest.date());
        results.setTestByOwnerCondition(ownerTest.condition());

        results.setTestByUserPerformed(userTest.performed());
        results.setTestByUserTestResult(userTest.result());
        results.setTestByUserTesterName(userTest.tester());
        results.setTestByUserDate(userTest.date());
        results.setTestByUserCondition(userTest.condition());

        results.setTestSecurityPerformed(securityTest.performed());
        results.setTestSecurityTestResult(securityTest.result());
        results.setTestSecurityTesterName(securityTest.tester());
        results.setTestSecurityDate(securityTest.date());
        results.setTestSecurityCondition(securityTest.condition());

        results.setNotes(dto.getNotes());

        ExecutionResults saved = executionResultRepository.save(results);


        // โหมด "แก้ไข" (keepStatus) → ไม่เปลี่ยนสถานะ — ใช้ได้ทั้ง ADMIN และ Assignee ที่แก้ไขผล
        boolean execKeepStatus = Boolean.TRUE.equals(dto.getKeepStatus());
        if (!execKeepStatus) {
            ChangeStatus oldStatus = cr.getStatus();
            ChangeStatus newStatus;
            String note;
            if (success) {
                newStatus = ChangeStatus.MONITORING;
                note = "ดำเนินการสำเร็จ เข้าสู่ช่วงเฝ้าระวัง";
            } else if (cr.isStandardPreApproved() && Boolean.TRUE.equals(dto.getRollbackPerformed())) {
                // Standard (pre-approved) คงเดิม: ไม่สำเร็จ + กู้คืนแล้ว → กลับไปดำเนินการใหม่
                newStatus = ChangeStatus.IN_PROGRESS;
                note = "ดำเนินการไม่สำเร็จ กู้คืนระบบเรียบร้อย รอดำเนินการใหม่";
            } else {
                // บันทึกผล "ไม่สำเร็จ" → ปิดคำร้องเป็นไม่สำเร็จทันที + เข้าสู่ขั้นรอลงนามรับทราบผล
                newStatus = ChangeStatus.CLOSED_FAILED;
                String rb = Boolean.TRUE.equals(dto.getRollbackPerformed()) ? " (กู้คืนระบบเรียบร้อย)" : "";
                note = "ดำเนินการไม่สำเร็จ — ปิดคำร้องเป็นไม่สำเร็จ" + rb + ": " + dto.getFailureReason();
            }
            cr.setStatus(newStatus);
            changeRequestRepository.save(cr);
            statusHistoryService.record(cr, oldStatus, newStatus, currentUser, note);
        }

        return executionResultMapper.toDto(results);
    }

    @Override
    public List<ExecutionResultResponseDto> getExecutionHistory(UUID id, User currentUser){
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(()-> new RuntimeException("ไม่พบคำร้อง"));
        if (!canView(cr, currentUser)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ดูคำร้องนี้");
        }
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
        // D5: ปิดคำร้องได้เฉพาะผู้ที่ได้รับมอบหมาย (Assignee) ของคำร้องนี้เท่านั้น (System Owner/CM ปิดไม่ได้) — ADMIN ทำได้ทุกอย่าง
        if (!(isAssignedTo(cr, currentUser) || hasRole(currentUser, Role.ADMIN))) {
            throw new AccessDeniedException("เฉพาะผู้ที่ได้รับมอบหมาย (Assignee) ของคำร้องนี้เท่านั้นที่ปิดคำร้องได้");
        }

        // เช็กระยะเฝ้าระวังเฉพาะกรณีมาจาก MONITORING และไม่ได้สั่ง "ปิดงานทันที"
        boolean immediateClose = Boolean.TRUE.equals(dto.getImmediate());
        if (isMonitoring && !immediateClose) {
            List<StatusHistory> histories = statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr);
            // นับจาก "จุดที่เข้า MONITORING ครั้งแรก" (oldStatus != MONITORING) — ไม่ให้การบันทึกผลเฝ้าระวังมาลบวันเริ่ม
            LocalDateTime monitoringStartedAt = histories.stream()
                    .filter(h -> h.getNewStatus() == ChangeStatus.MONITORING
                            && h.getOldStatus() != ChangeStatus.MONITORING)
                    .map(StatusHistory::getChangedAt)
                    .findFirst()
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
            note = (immediateClose ? "ปิดงานทันที (ข้ามการเฝ้าระวังครบกำหนด) — ไม่พบผลกระทบ" : "ไม่พบผลกระทบ ปิดคำร้องเรียบร้อย")
                    + (dto.getNote() != null ? " หมายเหตุ: " + dto.getNote() : "");
        }

        cr.setStatus(newStatus);
        ChangeRequest saved = changeRequestRepository.save(cr);
        statusHistoryService.record(saved, oldStatus, newStatus, currentUser, note);

        // Minor: ปิดงานแล้วต้องรอลงนามรับทราบ — แจ้งเตือน Service Owner และ System Owner (ของระบบ+ฝ่ายนี้)
        if ((newStatus == ChangeStatus.CLOSED_SUCCESS || newStatus == ChangeStatus.CLOSED_FAILED)
                && saved.getAcknowledgedBy() == null
                && saved.getChangeType() == ChangeType.MINOR) {
            String msg = "คำร้อง " + saved.getChangeCode() + " ปิดงานแล้ว — โปรดลงนามรับทราบผลการปิดคำร้อง";
            for (com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRule.RecipientRole role
                    : java.util.List.of(
                        com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRule.RecipientRole.SERVICE_OWNER,
                        com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRule.RecipientRole.SYSTEM_OWNER)) {
                for (User r : notificationRecipientResolver.resolve(role, saved, currentUser)) {
                    notificationService.notify(r, saved, msg);
                }
            }
        }

        return changeRequestMapper.toDto(saved);
    }

    @Override
    public ChangeRequestResponseDto cancel(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if (!cr.getRequester().getId().equals(currentUser.getId()) && !hasRole(currentUser, Role.ADMIN)) {
            throw new AccessDeniedException("คุณไม่มีสิทธิ์ยกเลิกคำร้องนี้");
        }

        // ยกเลิกได้แค่ตอนยังไม่เริ่มดำเนินการจริง
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.DRAFT && cr.getStatus() != ChangeStatus.SUBMITTED) {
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
    @Transactional
    public ChangeRequestResponseDto editCode(UUID id, com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeCodeUpdateDto dto, User currentUser) {
        if (!hasRole(currentUser, Role.ADMIN)) {
            throw new AccessDeniedException("เฉพาะผู้ดูแลระบบเท่านั้นที่แก้ไขรหัสคำร้องได้");
        }
        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));
        String code = dto == null ? null : dto.getChangeCode();
        if (code == null || !code.trim().toUpperCase().matches("^[A-Z]{3}-\\d{4}-\\d{3}$")) {
            throw new IllegalArgumentException("รหัสต้องอยู่ในรูปแบบ XXX-YYMM-NNN (เช่น REF-6903-001, CHN-6912-005)");
        }
        code = code.trim().toUpperCase();
        if (code.equals(cr.getChangeCode())) {
            return changeRequestMapper.toDto(cr);
        }
        if (changeRequestRepository.existsByChangeCode(code)) {
            throw new IllegalArgumentException("รหัสนี้ถูกใช้แล้ว: " + code);
        }
        String old = cr.getChangeCode();
        cr.setChangeCode(code);
        cr.setMonthlyReportCode(code);
        // ซิงก์คำนำหน้า ถ้าตรงกับตัวเลือกที่รู้จัก (ไม่ตรง = คงค่าเดิม)
        try {
            cr.setCodePrefix(ChangeCodePrefix.valueOf(code.substring(0, 3)));
        } catch (IllegalArgumentException ignore) {
            // prefix นอก enum — คง codePrefix เดิม; ไม่กระทบ flow
        }
        ChangeRequest saved = changeRequestRepository.save(cr);
        // บันทึกประวัติการแก้ไข (สถานะเดิม) เพื่อ traceability — ไม่เปลี่ยนสถานะ/ไม่ route
        statusHistoryService.record(saved, saved.getStatus(), saved.getStatus(), currentUser,
                "แก้ไขรหัสคำร้อง: " + (old == null ? "-" : old) + " → " + code);
        return changeRequestMapper.toDto(saved);
    }

    @Override
    public  ChangeRequestResponseDto acknowledge(UUID id, com.wongsakronDBD.ChangeRequest.domain.dtos.AcknowledgeDto dto, User currentUser){

        ChangeRequest cr = changeRequestRepository.findById(id).orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.CLOSED_SUCCESS && cr.getStatus() != ChangeStatus.CLOSED_FAILED) {
            throw new IllegalStateException("คำร้องนี้ยังไม่ถูกปิด ไม่สามารถลงนามรับทราบได้");
        }
        if (cr.getAcknowledgedBy() != null) {
            throw new IllegalStateException("คำร้องนี้ได้รับการลงนามรับทราบแล้ว");
        }
        // อนุญาต Service Owner หรือ System Owner ของระบบ+ฝ่ายนั้น (หรือ ADMIN) ให้ลงนามรับทราบได้
        boolean canAck = isServiceOwnerOf(cr, currentUser)
                || (hasRole(currentUser, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(currentUser, cr))
                || hasRole(currentUser, Role.ADMIN);
        if (!canAck) {
            throw new AccessDeniedException("ต้องเป็น Service Owner หรือ System Owner ของระบบและฝ่ายนี้เท่านั้นจึงจะลงนามรับทราบได้");
        }

        // ===== เอกสาร/หลักฐานที่แนบ: ติ๊ก "มี/ไม่มี" + ซิงก์กับไฟล์แนบจริง =====
        boolean fileExec = hasAttachmentOfCategory(cr, AttachmentCategory.EXECUTION_RESULT);
        boolean fileTest = hasAttachmentOfCategory(cr, AttachmentCategory.TEST_RESULT);
        boolean declaredExec = dto != null && Boolean.TRUE.equals(dto.getHasExecutionResult());
        boolean declaredTest = dto != null && Boolean.TRUE.equals(dto.getHasTestResult());
        // ถ้าเลือก "มี" ต้องมีไฟล์แนบจริง (บังคับ)
        if (declaredExec && !fileExec) {
            throw new IllegalStateException("เลือก \"มี\" เอกสารผลการดำเนินงาน แต่ยังไม่มีไฟล์แนบ — กรุณาแนบไฟล์ในหมวด \"เอกสารแนบผลการดำเนินงาน\" ก่อนลงนามรับทราบ");
        }
        if (declaredTest && !fileTest) {
            throw new IllegalStateException("เลือก \"มี\" เอกสารผลการทดสอบระบบ แต่ยังไม่มีไฟล์แนบ — กรุณาแนบไฟล์ในหมวด \"เอกสารแนบผลการทดสอบระบบ\" ก่อนลงนามรับทราบ");
        }
        // ค่าที่บันทึก = ที่ประกาศไว้ หรือมีไฟล์จริง (ถ้ามีไฟล์ภายหลัง → เป็น "มี" อัตโนมัติ)
        cr.setExecutionResultEvidence(declaredExec || fileExec);
        cr.setTestResultEvidence(declaredTest || fileTest);

        // ล็อกการลงนามรับทราบ: ตั้งครั้งแรกเท่านั้น — แก้ไขภายหลังไม่เปลี่ยนผู้ลงนาม/วันที่
        if (cr.getAcknowledgedBy() == null) {
            cr.setAcknowledgedBy(currentUser);
            cr.setAcknowledgedAt(LocalDateTime.now());
        }

        ChangeRequest saved = changeRequestRepository.save(cr);

        // บันทึกเป็นประวัติ (สถานะเดิม) เพื่อให้มีร่องรอย + แจ้งเตือนเจ้าของ/ผู้รับผิดชอบ
        statusHistoryService.record(saved, saved.getStatus(), saved.getStatus(), currentUser,
                "ลงนามรับทราบผลการปิดคำร้อง");

        return  changeRequestMapper.toDto(saved);
    }

    /** มีไฟล์แนบหมวดที่กำหนดในคำร้องหรือไม่ (null-safe) */
    private boolean hasAttachmentOfCategory(ChangeRequest cr, AttachmentCategory cat) {
        if (cr == null || cr.getAttachments() == null) {
            return false;
        }
        for (com.wongsakronDBD.ChangeRequest.domain.entities.Attachments a : cr.getAttachments()) {
            if (a != null && a.getCategory() == cat) {
                return true;
            }
        }
        return false;
    }
    @Override
    public ChangeRequestResponseDto retry(UUID id, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้องนี้"));

        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.EXECUTION_FAILED) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในสถานะที่ลองดำเนินการใหม่ได้");
        }
        if (!(isAssignedTo(cr, currentUser) || isSystemOwnerOf(cr, currentUser) || hasRole(currentUser, Role.CHANGE_MANAGER) || hasRole(currentUser, Role.ADMIN))) {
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

        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.REJECTED) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในสถานะที่ถูกปฏิเสธ");
        }
        if (!cr.getRequester().getId().equals(currentUser.getId()) && !hasRole(currentUser, Role.ADMIN)) {
            throw new IllegalStateException("คุณไม่มีสิทธิ์ส่งคำร้องนี้ใหม่");
        }

        SystemsOwn system = systemsOwnRepository.findById(dto.getSystemId())
                .orElseThrow(() -> new RuntimeException("ไม่พบระบบนี้"));

        cr.setChangeDetails(dto.getChangeDetails());
        cr.setRequesterUrgency(dto.getUrgency());
        cr.setSystem(system);
        if (dto.getExpectedCompletionDate() != null) cr.setExpectedCompletionData(dto.getExpectedCompletionDate());
        if (dto.getIncidentId() != null) cr.setIncidentId(dto.getIncidentId());
        if (dto.getChangeCategory() != null) cr.setChangeCategory(dto.getChangeCategory());
        if (cr.getChangeCategory() == null) {
            throw new IllegalStateException("กรุณาเลือกประเภทการเปลี่ยนแปลง (Hardware/Application)");
        }
        if (isBlank(dto.getChangeReason())) {
            throw new IllegalArgumentException("กรุณาระบุเหตุผลการเปลี่ยนแปลง");
        }
        cr.setChangeReason(dto.getChangeReason());

        boolean external = Boolean.TRUE.equals(dto.getExternalRequester());
        cr.setExternalRequester(external);
        if (external) {
            applyExternalRequester(cr, dto);
        }

        ChangeStatus oldStatus = cr.getStatus();
        // รีเซ็ตผลพิจารณาเบื้องต้น เพื่อให้คำร้องที่ถูกปฏิเสธกลับเข้าสู่ flow ได้จริง
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setRejectedStage(null);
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
        copy.setChangeReason(src.getChangeReason());
        copy.setIncidentId(src.getIncidentId());
        copy.setRequesterUrgency(src.getRequesterUrgency());
        copy.setSystem(src.getSystem());
        copy.setChangeCategory(src.getChangeCategory());
        copy.setExpectedCompletionData(src.getExpectedCompletionData());
        copy.setExternalRequester(src.getExternalRequester());
        copy.setExternalRequesterName(src.getExternalRequesterName());
        copy.setExternalRequesterPosition(src.getExternalRequesterPosition());
        copy.setExternalRequesterPhone(src.getExternalRequesterPhone());
        copy.setExternalRequesterEmail(src.getExternalRequesterEmail());
        copy.setExternalRequesterDepartment(src.getExternalRequesterDepartment());
        copy.setSponsorSystemAdmin(src.getSponsorSystemAdmin());
        copy.setStatus(ChangeStatus.DRAFT);
        copy.setRequiresCabApproval(false);

        ChangeRequest saved = changeRequestRepository.save(copy);
        String ref = (src.getChangeCode() != null ? src.getChangeCode() : "ฉบับร่าง");
        statusHistoryService.record(saved, null, ChangeStatus.DRAFT, currentUser,
                "สร้างคำร้องใหม่ (คัดลอกจาก " + ref + ")");
        return changeRequestMapper.toDto(saved);
    }

    private String generateChangeCode(ChangeRequest cr) {
        java.time.LocalDate base = cr.getSubmittedAt() != null
                ? cr.getSubmittedAt().toLocalDate()
                : java.time.LocalDate.now();
        int beYear = base.getYear() + 543;   // พ.ศ.
        String yymm = String.format("%02d%02d", beYear % 100, base.getMonthValue());
        String domainPrefix = cr.getCodePrefix() != null
                ? cr.getCodePrefix().name()                                   // ผู้ร้องขอเลือกเอง (CHI/CHS/CHN/CHM)
                : ((cr.getChangeCategory() == ChangeCategory.HARDWARE) ? "CHN" : "CHS"); // legacy: derive จากหมวด
        // รูปแบบ: {CHI|CHS|CHN|CHM}-{ปี พ.ศ. 2 หลักท้าย}{เดือน 2 หลัก}-{เลขรัน 3 หลัก}
        String prefix = domainPrefix + "-" + yymm + "-";
        // ล็อกต่อ "เดือน" (ทุกคำนำหน้าใช้ตัวนับร่วมกัน) กันรหัสชนกันเมื่อสร้างพร้อมกัน
        changeRequestRepository.lockChangeCodePrefix("CRCODE-" + yymm);
        // เลขรันนับรวมทุกคำนำหน้าภายในเดือนเดียวกัน (ขึ้นเดือนใหม่เริ่ม 001 ใหม่)
        Long maxSeq = changeRequestRepository.maxChangeSeqForMonth(yymm);
        long next = (maxSeq == null ? 0L : maxSeq) + 1;
        return prefix + String.format("%03d", next);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** ตั้งค่าผู้ร้องขอบุคคลภายนอก + ผู้ดูแลระบบ จนท. DBD ที่ลงนามกำกับ (ใช้ร่วมกันทั้ง submit/resubmit) */
    private void applyExternalRequester(ChangeRequest cr, ChangeRequestSubmitDto dto) {
        boolean external = Boolean.TRUE.equals(dto.getExternalRequester());
        cr.setExternalRequester(external);
        if (!external) {
            return;
        }
        if (isBlank(dto.getExternalRequesterName())) {
            throw new IllegalArgumentException("กรุณาระบุชื่อ-สกุลของผู้ร้องขอ (บุคคลภายนอก)");
        }
        if (dto.getSponsorSystemAdminId() == null) {
            throw new IllegalArgumentException("กรุณาระบุผู้ดูแลระบบ จนท. DBD ที่ลงนามกำกับ ก่อนส่งคำร้อง");
        }
        User sponsor = userRepository.findById(dto.getSponsorSystemAdminId())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));
        cr.setExternalRequesterName(dto.getExternalRequesterName());
        cr.setExternalRequesterPosition(dto.getExternalRequesterPosition());
        cr.setExternalRequesterPhone(dto.getExternalRequesterPhone());
        cr.setExternalRequesterEmail(dto.getExternalRequesterEmail());
        cr.setExternalRequesterDepartment(dto.getExternalRequesterDepartment());
        // ล็อกผู้ลงนามกำกับ (ผู้ดูแลระบบ จนท. DBD): ตั้งครั้งแรกเท่านั้น — แก้ไขภายหลังไม่เปลี่ยนผู้ลงนาม/วันที่
        if (cr.getSponsorSystemAdmin() == null) {
            cr.setSponsorSystemAdmin(sponsor);
            cr.setSponsorSignedAt(LocalDateTime.now());
        }
    }

    /** ค่าที่ผ่านการตรวจของผลทดสอบ 1 ชุด */
    private record TestFields(Boolean performed, TestResult result, String tester, LocalDate date, String condition) {
    }

    private TestFields resolveTest(String label, Boolean performed, TestResult result,
                                   String tester, LocalDate date, String condition) {
        boolean did = performed != null ? performed : (result != null && result != TestResult.NOT_TESTED);
        if (!did) {
            // ไม่ได้ทดสอบ → บังคับผลเป็น NOT_TESTED
            return new TestFields(false, TestResult.NOT_TESTED, tester, date, condition);
        }
        if (result == null) {
            throw new IllegalArgumentException("กรุณาระบุผลการทดสอบ" + label);
        }
        if (isBlank(tester)) {
            throw new IllegalArgumentException("กรุณาระบุผู้ทำการทดสอบ" + label);
        }
        if (date == null) {
            throw new IllegalArgumentException("กรุณาระบุวันที่ทดสอบ" + label);
        }
        if (result == TestResult.PASSED_WITH_CONDITIONS && isBlank(condition)) {
            throw new IllegalArgumentException("กรุณาระบุเงื่อนไขเมื่อผ่านแบบมีเงื่อนไข" + label);
        }
        return new TestFields(true, result, tester, date, condition);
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
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.MONITORING) {
            throw new IllegalStateException("คำร้องนี้ไม่ได้อยู่ในช่วงเฝ้าระวัง");
        }
        if (!(isSystemOwnerOf(cr, currentUser) || isAssignedTo(cr, currentUser) || hasRole(currentUser, Role.CHANGE_MANAGER) || hasRole(currentUser, Role.ADMIN))) {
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
        if (!hasRole(currentUser, Role.ADMIN) && cr.getStatus() != ChangeStatus.MONITORING) {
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

    /**
     * ผู้ใช้ถูก "มอบหมาย" ให้ดูแลคำร้องนี้จริงหรือไม่ (System Owner + ระบบ + สาย)
     * - ถ้า CR มีระบบ + changeCategory → ต้องมี system_owner_assignment ตรง (user, system, สาย)
     * - ถ้า CR ไม่มี category (ข้อมูลเก่า) → fallback เป็นเจ้าของระบบเดิม (systems.system_owner_id)
     */
    /** ถ้า (ระบบ + สาย) ยังไม่มี System Owner → แจ้งเตือน CM/Admin และห้ามบันทึก/ส่งคำร้อง */
    private void requireSystemOwnerConfigured(ChangeRequest cr) {
        if (cr.getSystem() == null || cr.getChangeCategory() == null
                || systemOwnerAssignmentService.hasOwner(cr.getSystem().getSystemId(), cr.getChangeCategory())) {
            return;
        }
        String side = cr.getChangeCategory() == ChangeCategory.HARDWARE ? "Hardware" : "Application";
        String sys = cr.getSystem().getName();
        String code = cr.getChangeCode() != null ? cr.getChangeCode() : "(ร่าง)";
        String alert = "คำร้อง " + code + ": ระบบ \"" + sys + "\" ยังไม่มี System Owner สาย " + side
                + " — กรุณาแจ้งผู้ดูแลระบบเพื่อตั้งค่า System Owner ของระบบนี้ก่อน จึงจะบันทึก/ส่งคำร้องได้";
        // แจ้งเตือน "ผู้ร้องขอ (ผู้เพิ่มคำร้อง)" เสมอ แม้จะเป็นผู้กดเอง
        try {
            User requester = cr.getRequester();
            if (requester != null && requester.getId() != null) {
                notificationService.notifyIndependent(requester, cr, alert);
            }
        } catch (Exception ignored) {
            // แจ้งเตือนไม่ใช่ส่วนบังคับ — อย่าให้กระทบการบล็อก
        }
        throw new IllegalStateException("ระบบ \"" + sys + "\" ยังไม่มี System Owner สาย " + side
                + " — กรุณาตั้งค่า System Owner ของระบบนี้ก่อนบันทึก/ส่งคำร้อง");
    }

    private boolean isAssignedToChangeRequest(User user, ChangeRequest cr) {
        if (user == null || cr == null) {
            return false;
        }
        SystemsOwn sys = cr.getSystem();
        if (sys == null) {
            return false;
        }
        if (cr.getChangeCategory() != null) {
            return systemOwnerAssignmentService.isAssigned(user.getId(), sys.getSystemId(), cr.getChangeCategory());
        }
        // legacy: CR เก่าที่ยังไม่มี category → เจ้าของระบบเดิม
        return sys.getSystemOwn() != null && sys.getSystemOwn().getId().equals(user.getId());
    }

    /** เป็น "ผู้อนุมัติคำร้อง" ของระบบที่คำร้องสังกัดอยู่หรือไม่ */
    private boolean isRequestApprover(User user, ChangeRequest cr) {
        return user != null && cr != null && cr.getSystem() != null
                && systemRequestApproverService.isApprover(user.getId(), cr.getSystem().getSystemId());
    }

    /** ระบบของคำร้องนี้ถูกกำหนด "ผู้อนุมัติคำร้อง" ไว้แล้วหรือยัง */
    private boolean systemHasRequestApprovers(ChangeRequest cr) {
        return cr != null && cr.getSystem() != null
                && systemRequestApproverService.hasApprover(cr.getSystem().getSystemId());
    }

    private void requireSystemOwner(ChangeRequest cr, User user) {
        boolean assignedSysOwner = hasRole(user, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(user, cr);
        if (assignedSysOwner || hasRole(user, Role.CHANGE_MANAGER) || hasRole(user, Role.ADMIN)) {
            return;
        }
        throw new AccessDeniedException("ต้องเป็น System Owner ที่ถูกมอบหมายของระบบและสายนี้เท่านั้น");
    }

    private void requireServiceOwner(ChangeRequest cr, User user) {
        if (isServiceOwnerOf(cr, user) || hasRole(user, Role.ADMIN)) {
            return;
        }
        throw new AccessDeniedException("ต้องเป็น Service Owner ของระบบนี้เท่านั้น");
    }

    private boolean canView(ChangeRequest cr, User user) {
        if (cr == null || user == null || user.getId() == null) {
            return false;
        }
        // เจ้าของคำร้อง
        if (cr.getRequester() != null && cr.getRequester().getId().equals(user.getId())) {
            return true;
        }
        // ผู้ถูกมอบหมาย
        if (cr.getChangeRequestAssignees() != null &&
                cr.getChangeRequestAssignees().stream()
                        .anyMatch(assignee -> assignee.getUser() != null
                                && assignee.getUser().getId().equals(user.getId()))) {
            return true;
        }

        // "ผู้อนุมัติคำร้อง" ของระบบนั้น ดูได้ (เป็นผู้พิจารณารับคำร้องของคำร้องนี้)
        if (isRequestApprover(user, cr)) {
            return true;
        }

        // Major (ISMS-3FM-011): CAB เป็นบทบาทระดับองค์กร ต้องเข้าถึงคำร้อง Major ได้ (ไม่กระทบ Minor/Standard)
        if (cr.getChangeType() == ChangeType.MAJOR && hasRole(user, Role.CAB)) {
            return true;
        }

        List<Role> roles = user.getRoles() == null ? List.of()
                : user.getRoles().stream().map(UserRole::getRole).toList();

        // Service Owner ของระบบนั้น ดูได้ (กัน NPE เมื่อยังไม่ตั้งเจ้าของระบบ)
        if (cr.getSystem() != null) {
            if (cr.getSystem().getServiceOwn() != null
                    && cr.getSystem().getServiceOwn().getId().equals(user.getId())) {
                return true;
            }
            // System Owner: เห็นได้เฉพาะระบบ+สายที่ตนถูกมอบหมาย (หรือ CR เก่าที่ fallback เจ้าของระบบเดิม)
            if (hasRole(user, Role.SYSTEM_OWNER) && isAssignedToChangeRequest(user, cr)) {
                // ช่วง "รอพิจารณารับคำร้อง" (SUBMITTED/PENDING): ถ้าระบบมี "ผู้อนุมัติคำร้อง" แล้ว
                // → System Owner ยังไม่เห็น/ดูไม่ได้ (เป็นงานของผู้อนุมัติคำร้อง)
                // ถ้ายังไม่ตั้งผู้อนุมัติ → เห็นได้เพื่ออนุมัติแทน (fallback)
                boolean pendingInitial = cr.getStatus() == ChangeStatus.SUBMITTED
                        && cr.getInitialDecision() == InitialDecision.PENDING;
                if (pendingInitial && systemHasRequestApprovers(cr)) {
                    return false;
                }
                return true;
            }
        }
        // Change Manager และ Admin เห็นได้ทุกคำร้อง (ดูแลกระบวนการโดยรวม)
        return roles.contains(Role.CHANGE_MANAGER) || roles.contains(Role.ADMIN);
    }


}
