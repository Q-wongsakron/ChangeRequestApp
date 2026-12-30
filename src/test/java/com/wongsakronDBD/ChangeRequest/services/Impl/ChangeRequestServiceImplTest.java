package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ApprovalDecisionDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ApprovalResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeCodeUpdateDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestCloseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ImpactAnalysisDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ImpactAnalysisResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.InitialDecisionDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ReviewImpactAnalysisDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.InitialDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.RejectedStage;
import com.wongsakronDBD.ChangeRequest.domain.dtos.MonitoringLogDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.StatusHistoryResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.TrackingItemDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.Approvals;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequestAssignee;
import com.wongsakronDBD.ChangeRequest.domain.entities.ExecutionResults;
import com.wongsakronDBD.ChangeRequest.domain.entities.ImpactAnalyses;
import com.wongsakronDBD.ChangeRequest.domain.entities.SystemsOwn;
import com.wongsakronDBD.ChangeRequest.domain.entities.StatusHistory;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ApprovalDecision;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCodePrefix;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeCategory;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.ApprovalMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ChangeRequestMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ExecutionResultMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ImpactAnalysisMapper;
import com.wongsakronDBD.ChangeRequest.repositories.ApprovalRepository;
import com.wongsakronDBD.ChangeRequest.repositories.AttachmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestAssigneeRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ExecutionResultRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ImpactAnalysisRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StatusHistoryRepository;
import com.wongsakronDBD.ChangeRequest.repositories.SystemsOwnRepository;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChangeRequestServiceImplTest {

    @Mock
    private ChangeRequestRepository changeRequestRepository;
    @Mock
    private StatusHistoryService statusHistoryService;
    @Mock
    private ChangeRequestMapper changeRequestMapper;
    @Mock
    private SystemsOwnRepository systemsOwnRepository;
    @Mock
    private ImpactAnalysisRepository impactAnalysisRepository;
    @Mock
    private ImpactAnalysisMapper impactAnalysisMapper;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApprovalRepository approvalRepository;
    @Mock
    private ApprovalMapper approvalMapper;
    @Mock
    private ChangeRequestAssigneeRepository changeRequestAssigneeRepository;
    @Mock
    private ExecutionResultRepository executionResultRepository;
    @Mock
    private ExecutionResultMapper executionResultMapper;
    @Mock
    private StatusHistoryRepository statusHistoryRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private com.wongsakronDBD.ChangeRequest.services.SystemOwnerAssignmentService systemOwnerAssignmentService;
    @Mock
    private com.wongsakronDBD.ChangeRequest.services.Impl.workflow.MajorChangeWorkflow majorChangeWorkflow;
    @Mock
    private com.wongsakronDBD.ChangeRequest.services.Impl.workflow.EmergencyChangeWorkflow emergencyChangeWorkflow;
    @Mock
    private com.wongsakronDBD.ChangeRequest.services.NotificationService notificationService;

    @Mock
    private com.wongsakronDBD.ChangeRequest.services.Impl.notification.NotificationRecipientResolver notificationRecipientResolver;
    @Mock
    private com.wongsakronDBD.ChangeRequest.services.SystemRequestApproverService systemRequestApproverService;

    @InjectMocks
    private ChangeRequestServiceImpl changeRequestService;

    @org.junit.jupiter.api.BeforeEach
    void stubSystemOwnerConfigured() {
        org.mockito.Mockito.lenient()
                .when(systemOwnerAssignmentService.hasOwner(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(true);
    }

    private User user(String fullName, Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName(fullName);
        u.setUsername("user." + fullName);
        List<UserRole> userRoles = new java.util.ArrayList<>();
        for (Role role : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(role);
            userRoles.add(ur);
        }
        u.setRoles(userRoles);
        return u;
    }

    private ChangeRequest changeRequest(ChangeStatus status) {
        ChangeRequest cr = new ChangeRequest();
        cr.setChangeId(UUID.randomUUID());
        cr.setStatus(status);
        return cr;
    }

    /** ผูก "ระบบ" ให้คำร้อง เพื่อให้การเช็คเจ้าของระบบผ่าน */
    private void withSystem(ChangeRequest cr, User systemOwner, User serviceOwner) {
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        sys.setName("ระบบทดสอบ");
        sys.setSystemOwn(systemOwner);
        sys.setServiceOwn(serviceOwner);
        cr.setSystem(sys);
    }

    @Test
    void getMyTasks_systemOwner_returnsScreeningQueue() {
        User systemOwner = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest screening = changeRequest(ChangeStatus.SCREENING);
        withSystem(screening, systemOwner, user("Service Owner", Role.SERVICE_OWNER));
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(screening.getChangeId());
        dto.setStatus(ChangeStatus.SCREENING);

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.SCREENING ? List.of(screening) : List.<ChangeRequest>of());
        when(changeRequestMapper.toDto(screening)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(systemOwner);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(ChangeStatus.SCREENING);
    }

    @Test
    void getMyTasks_systemOwner_doesNotShowApprovedOthersOwn() {
        // หลังมอบหมาย+อนุมัติแล้ว งานไม่ใช่ของ System Owner อีก → ต้องไม่โผล่ในคิว
        User systemOwner = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest approved = changeRequest(ChangeStatus.APPROVED);
        withSystem(approved, systemOwner, user("Service Owner", Role.SERVICE_OWNER));

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.APPROVED ? List.of(approved) : List.<ChangeRequest>of());

        assertThat(changeRequestService.getMyTasks(systemOwner)).isEmpty();
    }

    @Test
    void getMyTasks_serviceOwner_includesClosedPendingAcknowledgment() {
        User serviceOwner = user("Service Owner", Role.SERVICE_OWNER);
        ChangeRequest closed = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        withSystem(closed, user("System Owner", Role.SYSTEM_OWNER), serviceOwner);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(closed.getChangeId());
        dto.setStatus(ChangeStatus.CLOSED_SUCCESS);

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.CLOSED_SUCCESS ? List.of(closed) : List.<ChangeRequest>of());
        when(changeRequestMapper.toDto(closed)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(serviceOwner);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(ChangeStatus.CLOSED_SUCCESS);
    }

    @Test
    void getMyTasks_pendingApproval_hiddenUntilReviewedByChangeManager() {
        User serviceOwner = user("Service Owner", Role.SERVICE_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setRequiresCabApproval(false);
        withSystem(cr, user("System Owner", Role.SYSTEM_OWNER), serviceOwner);

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.PENDING_APPROVAL ? List.of(cr) : List.<ChangeRequest>of());

        // มีผลวิเคราะห์แต่ยังไม่ลงนามทบทวน → ยังอนุมัติไม่ได้ จึงไม่ควรอยู่ในคิว
        ImpactAnalyses pending = new ImpactAnalyses();
        pending.setChangeRequest(cr);
        pending.setReviewedBy(null);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId()))
                .thenReturn(Optional.of(pending));

        assertThat(changeRequestService.getMyTasks(serviceOwner)).isEmpty();
    }

    @Test
    void getMyTasks_pendingApproval_shownWhenReviewed_andOwner() {
        User serviceOwner = user("Service Owner", Role.SERVICE_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setRequiresCabApproval(false);
        withSystem(cr, user("System Owner", Role.SYSTEM_OWNER), serviceOwner);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(cr.getChangeId());

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.PENDING_APPROVAL ? List.of(cr) : List.<ChangeRequest>of());
        ImpactAnalyses reviewed = new ImpactAnalyses();
        reviewed.setChangeRequest(cr);
        reviewed.setReviewedBy(user("Change Manager", Role.CHANGE_MANAGER));
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId()))
                .thenReturn(Optional.of(reviewed));
        when(changeRequestMapper.toDto(cr)).thenReturn(dto);

        assertThat(changeRequestService.getMyTasks(serviceOwner)).hasSize(1);
    }

    @Test
    void getMyTasks_assignee_returnsAssignedApproved() {
        User assignee = user("สมปอง", Role.ASSIGNEE);
        ChangeRequest assigned = changeRequest(ChangeStatus.APPROVED);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(assigned.getChangeId());
        dto.setStatus(ChangeStatus.APPROVED);

        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(assigned);
        link.setUser(assignee);
        assigned.setChangeRequestAssignees(List.of(link));

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.APPROVED ? List.of(assigned) : List.<ChangeRequest>of());
        when(changeRequestMapper.toDto(assigned)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(assignee);

        assertThat(result).hasSize(1);
        verify(changeRequestRepository).findByStatus(ChangeStatus.APPROVED);
    }

    @Test
    void getMyTracking_aggregatesRolesAndDedupesByChangeRequest() {
        User actor = user("ผู้ปฏิบัติงาน", Role.ASSIGNEE, Role.SERVICE_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);

        // (ข) เคยถูกมอบหมาย → repository คืนรายการ ChangeRequest ที่ user เป็น assignee
        when(changeRequestRepository.findByChangeRequestAssigneesUserId(actor.getId())).thenReturn(List.of(cr));

        Approvals approval = new Approvals();
        approval.setChangeRequest(cr);
        approval.setApprover(actor);
        approval.setDecidedAt(LocalDateTime.now());
        when(approvalRepository.findByApproverId(actor.getId())).thenReturn(List.of(approval));

        ExecutionResults exec = new ExecutionResults();
        exec.setChangeRequest(cr);
        exec.setExecutedBy(actor);
        exec.setExecutedAt(LocalDateTime.now());
        when(executionResultRepository.findByExecutedById(actor.getId())).thenReturn(List.of(exec));

        when(changeRequestRepository.findByAcknowledgedById(actor.getId())).thenReturn(List.of());

        List<TrackingItemDto> result = changeRequestService.getMyTracking(actor);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMyRoles()).contains("ASSIGNEE", "APPROVER", "EXECUTOR");
        assertThat(result.get(0).getMyLastActionAt()).isNotNull();
    }

    @Test
    void getAuditSummary_requester_isForbidden() {
        // Requester ต้องเข้าถึงรายงานย้อนหลังไม่ได้ (403)
        User requester = user("Requester", Role.REQUESTER);
        assertThatThrownBy(() -> changeRequestService.getAuditSummary(new AuditFilterDto(), requester))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getAuditSummary_admin_returnsCounts() {
        User admin = user("Admin", Role.ADMIN);
        when(changeRequestRepository.count(any(org.springframework.data.jpa.domain.Specification.class))).thenReturn(7L);

        AuditSummaryDto s = changeRequestService.getAuditSummary(new AuditFilterDto(), admin);

        assertThat(s.getTotal()).isEqualTo(7L);
        assertThat(s.getInProgress()).isEqualTo(7L);
        assertThat(s.getClosedSuccess()).isEqualTo(7L);
    }

    @Test
    void getMyTasks_systemOwner_seesOnlyAssigned() {
        User so = user("System Owner", Role.SYSTEM_OWNER);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());

        ChangeRequest assigned = changeRequest(ChangeStatus.SCREENING);
        assigned.setChangeCategory(ChangeCategory.HARDWARE);
        assigned.setSystem(sys);
        ChangeRequest other = changeRequest(ChangeStatus.SCREENING);
        other.setChangeCategory(ChangeCategory.APPLICATION);
        other.setSystem(sys);

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == ChangeStatus.SCREENING ? List.of(assigned, other) : List.<ChangeRequest>of());
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(true);
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.APPLICATION)).thenReturn(false);
        when(changeRequestMapper.toDto(assigned)).thenReturn(new ChangeRequestResponseDto());

        assertThat(changeRequestService.getMyTasks(so)).hasSize(1);
    }

    @Test
    void impactAnalysis_whenNotAssigned_isRejected() {
        User so = user("System Owner", Role.SYSTEM_OWNER);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setSystem(sys);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(false);

        ImpactAnalysisDto dto = new ImpactAnalysisDto();
        dto.setImpactLevel(ImpactLevel.MEDIUM);

        assertThatThrownBy(() -> changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, so))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void impactAnalysis_minor_setsUrgencyAndMovesToPendingReview() {
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        User so = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, so, so);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.empty());
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(inv -> inv.getArgument(0));
        when(impactAnalysisMapper.toDto(any(ImpactAnalyses.class))).thenReturn(new ImpactAnalysisResponseDto());
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(so);
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ImpactAnalysisDto dto = new ImpactAnalysisDto();
        dto.setImpactLevel(ImpactLevel.MEDIUM);
        dto.setUrgency(UrgencyLevel.URGENT);
        dto.setHasChangePlan(false);
        dto.setHasBackupPlan(false);
        dto.setHasRollBackPlan(false);

        changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, so);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.PENDING_REVIEW);
        assertThat(cr.getImpactLevel()).isEqualTo(ImpactLevel.MEDIUM);
        assertThat(cr.getSystemOwnerUrgency()).isEqualTo(UrgencyLevel.URGENT);
    }

    @Test
    void initialDecision_approve_movesToScreening_andSetsApproved() {
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenReturn(new ChangeRequestResponseDto());

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        changeRequestService.initialDecision(cr.getChangeId(), dto, cm);

        assertThat(cr.getInitialDecision()).isEqualTo(InitialDecision.APPROVED);
        // ยุบรวมขั้น classify: อนุมัติรับคำร้อง → เข้าสู่ขั้นวิเคราะห์ผลกระทบ (SCREENING) ทันที
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);
    }

    @Test
    void initialDecision_reject_setsRejected_andStageInitial() {
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenReturn(new ChangeRequestResponseDto());

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.REJECTED);
        dto.setNote("ไม่เข้าเงื่อนไข");

        changeRequestService.initialDecision(cr.getChangeId(), dto, cm);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.REJECTED);
        assertThat(cr.getRejectedStage()).isEqualTo(RejectedStage.INITIAL);
    }

    @Test
    void initialDecision_wrongStatus_isRejected() {
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.initialDecision(cr.getChangeId(), dto, cm))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void initialDecision_nonPrivileged_isDenied() {
        User svc = user("Service Owner", Role.SERVICE_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.initialDecision(cr.getChangeId(), dto, svc))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void initialDecision_byRequestApprover_isAllowed() {
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        User approver = user("ผู้อนุมัติคำร้อง", Role.REQUESTER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setSystem(sys);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(systemRequestApproverService.isApprover(approver.getId(), sys.getSystemId())).thenReturn(true);
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenReturn(new ChangeRequestResponseDto());

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        changeRequestService.initialDecision(cr.getChangeId(), dto, approver);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);
        assertThat(cr.getInitialDecision()).isEqualTo(InitialDecision.APPROVED);
    }

    @Test
    void initialDecision_whenApproversConfigured_assignedSystemOwnerIsDenied() {
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        User so = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setSystem(sys);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(systemRequestApproverService.hasApprover(sys.getSystemId())).thenReturn(true);
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(true);

        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.initialDecision(cr.getChangeId(), dto, so))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("ผู้อนุมัติคำร้อง");
    }

    @Test
    void submittedVisibleToRequestApproverButNotSystemOwner_thenOwnerAfterApproval() {
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        User so = user("System Owner", Role.SYSTEM_OWNER);
        User approver = user("ผู้อนุมัติคำร้อง", Role.REQUESTER);

        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setChangeCode("CR-FLOW-1");
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setSystem(sys);

        when(changeRequestRepository.findByStatus(any())).thenAnswer(inv ->
                inv.getArgument(0) == cr.getStatus() ? List.of(cr) : List.<ChangeRequest>of());
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenAnswer(inv -> {
            ChangeRequest c = inv.getArgument(0);
            ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
            dto.setChangeId(c.getChangeId());
            dto.setStatus(c.getStatus());
            return dto;
        });
        when(systemRequestApproverService.hasApprover(sys.getSystemId())).thenReturn(true);
        when(systemRequestApproverService.isApprover(approver.getId(), sys.getSystemId())).thenReturn(true);
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(true);

        // 1) หลังผู้ร้องขอยื่น: ผู้อนุมัติคำร้องเห็น / System Owner (ผู้รับผิดชอบขั้นถัดไป) ยังไม่เห็น
        assertThat(changeRequestService.getMyTasks(approver))
                .extracting(ChangeRequestResponseDto::getChangeId).containsExactly(cr.getChangeId());
        assertThat(changeRequestService.getMyTasks(so)).isEmpty();

        // 2) ผู้อนุมัติคำร้องอนุมัติรับคำร้อง → เข้าสู่ SCREENING
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        InitialDecisionDto dto = new InitialDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);
        changeRequestService.initialDecision(cr.getChangeId(), dto, approver);
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);

        // 3) หลังอนุมัติ: System Owner เห็น (ขั้นถัดไป) / ผู้อนุมัติคำร้องไม่เห็นแล้ว
        assertThat(changeRequestService.getMyTasks(so))
                .extracting(ChangeRequestResponseDto::getChangeId).containsExactly(cr.getChangeId());
        assertThat(changeRequestService.getMyTasks(approver)).isEmpty();
    }

    @Test
    void canView_submitted_approverCanOpenDetail_butAssignedSystemOwnerCannot() {
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        User so = user("System Owner", Role.SYSTEM_OWNER);
        User approver = user("ผู้อนุมัติคำร้อง", Role.REQUESTER);

        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setInitialDecision(InitialDecision.PENDING);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setSystem(sys);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr)).thenReturn(List.of());
        when(systemRequestApproverService.isApprover(approver.getId(), sys.getSystemId())).thenReturn(true);
        when(systemRequestApproverService.hasApprover(sys.getSystemId())).thenReturn(true);
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(true);

        // ผู้อนุมัติคำร้องเปิดรายละเอียดได้ (ไม่ throw)
        assertThat(changeRequestService.getStatusHistory(cr.getChangeId(), approver)).isEmpty();
        // System Owner ที่รับผิดชอบขั้นถัดไป ยังเปิด/ดูไม่ได้ในสถานะนี้
        assertThatThrownBy(() -> changeRequestService.getStatusHistory(cr.getChangeId(), so))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void impactAnalysis_whenNotScreening_isRejected() {
        User so = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        withSystem(cr, so, so);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ImpactAnalysisDto dto = new ImpactAnalysisDto();

        assertThatThrownBy(() -> changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, so))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("จัดประเภท");
    }

    @Test
    void getMyTracking_emptyWhenNoParticipation() {
        User actor = user("ไม่มีส่วนร่วม", Role.REQUESTER);
        when(changeRequestRepository.findByChangeRequestAssigneesUserId(actor.getId())).thenReturn(List.of());
        when(approvalRepository.findByApproverId(actor.getId())).thenReturn(List.of());
        when(impactAnalysisRepository.findByAnalyzedById(actor.getId())).thenReturn(List.of());
        when(impactAnalysisRepository.findByReviewedById(actor.getId())).thenReturn(List.of());
        when(executionResultRepository.findByExecutedById(actor.getId())).thenReturn(List.of());
        when(changeRequestRepository.findByAcknowledgedById(actor.getId())).thenReturn(List.of());

        assertThat(changeRequestService.getMyTracking(actor)).isEmpty();
    }

    @Test
    void getStatusHistory_mapsTimelineEntries() {
        UUID id = UUID.randomUUID();
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setChangeId(id);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        LocalDateTime changedAt = LocalDateTime.now();
        cr.setRequester(actor);

        StatusHistory history = new StatusHistory();
        history.setStatusHistoryId(UUID.randomUUID());
        history.setChangeRequest(cr);
        history.setOldStatus(ChangeStatus.DRAFT);
        history.setNewStatus(ChangeStatus.SUBMITTED);
        history.setChangedBy(actor);
        history.setNote("ผู้ร้องขอยืนยันส่งคำร้อง");
        history.setChangedAt(changedAt);

        when(changeRequestRepository.findById(id)).thenReturn(Optional.of(cr));
        when(statusHistoryRepository.findByChangeRequestOrderByChangedAtAsc(cr)).thenReturn(List.of(history));

        List<StatusHistoryResponseDto> result = changeRequestService.getStatusHistory(id, actor);

        assertThat(result).hasSize(1);
        StatusHistoryResponseDto dto = result.get(0);
        assertThat(dto.getOldStatus()).isEqualTo(ChangeStatus.DRAFT);
        assertThat(dto.getNewStatus()).isEqualTo(ChangeStatus.SUBMITTED);
        assertThat(dto.getChangedByName()).isEqualTo("System Owner");
        assertThat(dto.getNote()).isEqualTo("ผู้ร้องขอยืนยันส่งคำร้อง");
        assertThat(dto.getChangedAt()).isEqualTo(changedAt);
    }

    @Test
    void getStatusHistory_throwsWhenRequestNotFound() {
        UUID id = UUID.randomUUID();
        when(changeRequestRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> changeRequestService.getStatusHistory(id, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("ไม่พบคำร้อง");
    }

    @Test
    void review_major_setsCabApprovalAndEntersMajorWorkflow() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setChangeRequest(cr);
        impact.setHasChangePlan(false);
        impact.setHasRollbackPlan(false);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(inv -> inv.getArgument(0));
        when(impactAnalysisMapper.toDto(any(ImpactAnalyses.class))).thenReturn(new ImpactAnalysisResponseDto());
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(majorChangeWorkflow.initialStatus()).thenReturn(ChangeStatus.CAB_MEETING_SCHEDULED);

        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto();
        dto.setChangeType(ChangeType.MAJOR);
        dto.setCodePrefix(ChangeCodePrefix.CHN);

        changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, cm);

        assertThat(cr.getChangeType()).isEqualTo(ChangeType.MAJOR);
        assertThat(cr.getRequiresCabApproval()).isTrue();
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CAB_MEETING_SCHEDULED);
    }

    @Test
    void review_minor_movesToPendingApproval() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setChangeRequest(cr);
        impact.setHasChangePlan(false);
        impact.setHasRollbackPlan(false);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(inv -> inv.getArgument(0));
        when(impactAnalysisMapper.toDto(any(ImpactAnalyses.class))).thenReturn(new ImpactAnalysisResponseDto());
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto();
        dto.setChangeType(ChangeType.MINOR);
        dto.setCodePrefix(ChangeCodePrefix.CHN);

        changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, cm);

        assertThat(cr.getChangeType()).isEqualTo(ChangeType.MINOR);
        assertThat(cr.getRequiresCabApproval()).isFalse();
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.PENDING_APPROVAL);
    }

    @Test
    void decide_whenCabRequired_deniesNonCab() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setRequiresCabApproval(true);
        User serviceOwner = user("Service Owner", Role.SERVICE_OWNER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.decide(cr.getChangeId(), dto, serviceOwner))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("CAB");
        verify(approvalRepository, never()).save(any());
    }

    @Test
    void decide_whenCabRequired_allowsCab() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setRequiresCabApproval(true);
        User cab = user("CAB Member", Role.CAB);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(approvalRepository.save(any(Approvals.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(approvalMapper.toDto(any(Approvals.class))).thenReturn(new ApprovalResponseDto());

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        changeRequestService.decide(cr.getChangeId(), dto, cab);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.APPROVED);
    }

    @Test
    void decide_byAssignedSystemOwner_allowed() {
        User so = user("SO HW", Role.SYSTEM_OWNER);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setSystem(sys);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(true);
        when(approvalRepository.save(any(Approvals.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(approvalMapper.toDto(any(Approvals.class))).thenReturn(new ApprovalResponseDto());

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        changeRequestService.decide(cr.getChangeId(), dto, so);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.APPROVED);
    }

    @Test
    void decide_byNonAssignedSystemOwner_denied() {
        User so = user("SO other side", Role.SYSTEM_OWNER);
        SystemsOwn sys = new SystemsOwn();
        sys.setSystemId(UUID.randomUUID());
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        cr.setChangeCategory(ChangeCategory.HARDWARE);
        cr.setSystem(sys);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(systemOwnerAssignmentService.isAssigned(so.getId(), sys.getSystemId(), ChangeCategory.HARDWARE)).thenReturn(false);

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.decide(cr.getChangeId(), dto, so))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void decide_byChangeManager_allowed() {
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(approvalRepository.save(any(Approvals.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(approvalMapper.toDto(any(Approvals.class))).thenReturn(new ApprovalResponseDto());

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        changeRequestService.decide(cr.getChangeId(), dto, cm);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.APPROVED);
    }

    @Test
    void decide_whenMinor_deniesCab() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        User cab = user("CAB Member", Role.CAB);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ApprovalDecisionDto dto = new ApprovalDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> changeRequestService.decide(cr.getChangeId(), dto, cab))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Service Owner");
    }

    @Test
    void submitImpactAnalysis_linksToChangeRequestAndPersistsAllFields() {
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.empty());
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(inv -> inv.getArgument(0));
        when(impactAnalysisMapper.toDto(any(ImpactAnalyses.class))).thenReturn(new ImpactAnalysisResponseDto());

        // D4: ต้องมีผู้รับผิดชอบอย่างน้อย 1 คนก่อนส่งให้ CM ลงนาม
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(actor);
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));

        ImpactAnalysisDto dto = new ImpactAnalysisDto();
        dto.setAffectSystems("ระบบ A");
        dto.setRisks("ความเสี่ยง");
        dto.setMitigationMeasures("มาตรการ");
        dto.setHasChangePlan(true);
        dto.setHasBackupPlan(false);
        dto.setHasRollBackPlan(true);
        dto.setChanePlanDetail("plan detail");
        dto.setRollbackPlanDetail("rollback detail");

        changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, actor);

        ArgumentCaptor<ImpactAnalyses> captor = ArgumentCaptor.forClass(ImpactAnalyses.class);
        verify(impactAnalysisRepository).save(captor.capture());
        ImpactAnalyses saved = captor.getValue();
        assertThat(saved.getChangeRequest()).isEqualTo(cr);
        assertThat(saved.getAffectedSystems()).isEqualTo("ระบบ A");
        assertThat(saved.getRollbackPlanDetail()).isEqualTo("rollback detail");
        assertThat(saved.isHasRollbackPlan()).isTrue();
        assertThat(saved.getAnalyzedBy()).isEqualTo(actor);
        // บันทึกผลวิเคราะห์+มอบหมายแล้ว ส่งต่อให้ Change Manager ลงนามทบทวน → PENDING_REVIEW
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.PENDING_REVIEW);
    }

    @Test
    void submitImpactAnalysis_withoutAssignee_isRejected() {
        // D4: ห้ามส่งต่อให้ CM ลงนามถ้ายังไม่มีผู้รับผิดชอบ (กันคำร้องค้างที่ไม่มีใครดำเนินการได้)
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of());

        ImpactAnalysisDto dto = new ImpactAnalysisDto();
        dto.setHasChangePlan(false);
        dto.setHasBackupPlan(false);
        dto.setHasRollBackPlan(false);

        assertThatThrownBy(() -> changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, actor))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ผู้รับผิดชอบ");
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING); // สถานะต้องไม่เปลี่ยน
        verify(changeRequestRepository, never()).save(any());
    }

    @Test
    void reviewImpactAnalysis_atScreening_isRejected() {
        // D3: ลงนามทบทวนได้เฉพาะสถานะ PENDING_REVIEW เท่านั้น
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.reviewImpactAnalysis(cr.getChangeId(), null, cm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("รอทบทวนผลวิเคราะห์");
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);
    }

    @Test
    void reviewImpactAnalysis_atPendingReview_movesToPendingApproval() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setChangeRequest(cr);
        impact.setHasChangePlan(false);
        impact.setHasRollbackPlan(false);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(inv -> inv.getArgument(0));
        when(impactAnalysisMapper.toDto(any(ImpactAnalyses.class))).thenReturn(new ImpactAnalysisResponseDto());

        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto();
        dto.setChangeType(ChangeType.MINOR);
        dto.setCodePrefix(ChangeCodePrefix.CHN);

        changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, cm);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.PENDING_APPROVAL);
        assertThat(impact.getReviewedBy()).isEqualTo(cm);
    }

    @Test
    void review_withoutChangeType_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setChangeRequest(cr);
        impact.setHasChangePlan(false);
        impact.setHasRollbackPlan(false);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));

        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto(); // ไม่ตั้ง changeType

        assertThatThrownBy(() -> changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, cm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ประเภทการเปลี่ยนแปลง");
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.PENDING_REVIEW);
    }

    @Test
    void editCode_admin_setsCodeSyncsAndKeepsStatus() {
        User admin = user("ผู้ดูแลระบบ", Role.ADMIN);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.existsByChangeCode("CHN-6912-999")).thenReturn(false);
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenReturn(new ChangeRequestResponseDto());

        ChangeCodeUpdateDto dto = new ChangeCodeUpdateDto();
        dto.setChangeCode("chn-6912-999");
        changeRequestService.editCode(cr.getChangeId(), dto, admin);

        assertThat(cr.getChangeCode()).isEqualTo("CHN-6912-999");
        assertThat(cr.getMonthlyReportCode()).isEqualTo("CHN-6912-999");
        assertThat(cr.getCodePrefix()).isEqualTo(ChangeCodePrefix.CHN);
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SUBMITTED); // ไม่เปลี่ยนสถานะ
    }

    @Test
    void editCode_nonAdmin_isDenied() {
        User so = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        ChangeCodeUpdateDto dto = new ChangeCodeUpdateDto();
        dto.setChangeCode("CHN-6912-999");
        assertThatThrownBy(() -> changeRequestService.editCode(cr.getChangeId(), dto, so))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void editCode_invalidFormat_isRejected() {
        User admin = user("ผู้ดูแลระบบ", Role.ADMIN);
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        ChangeCodeUpdateDto dto = new ChangeCodeUpdateDto();
        dto.setChangeCode("BAD");
        assertThatThrownBy(() -> changeRequestService.editCode(cr.getChangeId(), dto, admin))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void close_bySystemOwner_isRejected() {
        // D5: ปิดคำร้องได้เฉพาะ Assignee ที่ถูกมอบหมาย (System Owner ปิดไม่ได้)
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        User sysOwner = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, sysOwner, user("Service Owner", Role.SERVICE_OWNER));
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        ChangeRequestCloseDto dto = new ChangeRequestCloseDto();
        dto.setImmediate(true);

        assertThatThrownBy(() -> changeRequestService.close(cr.getChangeId(), dto, sysOwner))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Assignee");
    }

    private ExecutionResultDto successExecution() {
        ExecutionResultDto dto = new ExecutionResultDto();
        dto.setSuccess(true);
        dto.setRollbackPerformed(false);
        return dto;
    }

    @Test
    void submitExecutionResult_assignedUser_success_movesToMonitoring() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(actor);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(executionResultMapper.toDto(any(ExecutionResults.class))).thenReturn(new ExecutionResultResponseDto());

        changeRequestService.submitExecutionResult(cr.getChangeId(), successExecution(), actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.MONITORING);
        verify(executionResultRepository).save(any(ExecutionResults.class));
    }

    @Test
    void submitExecutionResult_allowsInProgressStatus() {
        ChangeRequest cr = changeRequest(ChangeStatus.IN_PROGRESS);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(actor);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(executionResultMapper.toDto(any(ExecutionResults.class))).thenReturn(new ExecutionResultResponseDto());

        changeRequestService.submitExecutionResult(cr.getChangeId(), successExecution(), actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.MONITORING);
    }

    @Test
    void submitExecutionResult_unassignedUser_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        User outsider = user("outsider", Role.ASSIGNEE);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of());

        assertThatThrownBy(() -> changeRequestService.submitExecutionResult(cr.getChangeId(), successExecution(), outsider))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ไม่ได้รับมอบหมาย");
        verify(executionResultRepository, never()).save(any());
    }

    @Test
    void submitExecutionResult_failureWithoutReason_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));

        ExecutionResultDto dto = new ExecutionResultDto();
        dto.setSuccess(false);
        dto.setRollbackPerformed(false);

        assertThatThrownBy(() -> changeRequestService.submitExecutionResult(cr.getChangeId(), dto, actor))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("สาเหตุ");
    }

    @Test
    void submitExecutionResult_whenNotApproved_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_APPROVAL);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.submitExecutionResult(cr.getChangeId(), successExecution(), actor))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void submitExecutionResult_assignedButBeforeApproval_isRejected() {
        // คำร้องยังไม่ผ่านการอนุมัติ (SCREENING) → ต้องถูกปฏิเสธก่อนถึงขั้นตรวจ Assignee
        ChangeRequest cr = changeRequest(ChangeStatus.SCREENING);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.submitExecutionResult(cr.getChangeId(), successExecution(), actor))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ยังไม่ถึงขั้น");
    }

    @Test
    void review_standard_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("Change Manager", Role.CHANGE_MANAGER);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setChangeRequest(cr);
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));

        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto();
        dto.setChangeType(ChangeType.STANDARD);

        assertThatThrownBy(() -> changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, cm))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Minor");
    }

    @Test
    void submitExecutionResult_failedWithRollback_closesAsFailed() {
        // บันทึกผล "ไม่สำเร็จ" แม้กู้คืนระบบแล้ว → ต้องปิดเป็น CLOSED_FAILED (ไม่ค้างที่ IN_PROGRESS)
        ChangeRequest cr = changeRequest(ChangeStatus.IN_PROGRESS);
        User actor = user("สมปอง ผู้ดำเนินการ", Role.ASSIGNEE);
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(actor);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(executionResultMapper.toDto(any(ExecutionResults.class))).thenReturn(new ExecutionResultResponseDto());

        ExecutionResultDto dto = new ExecutionResultDto();
        dto.setSuccess(false);
        dto.setFailureReason("ระบบล่ม");
        dto.setRollbackPerformed(true);

        changeRequestService.submitExecutionResult(cr.getChangeId(), dto, actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.CLOSED_FAILED);
    }

    @Test
    void logMonitoring_requiresMonitoringStatus() {
        ChangeRequest cr = changeRequest(ChangeStatus.APPROVED);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        MonitoringLogDto dto = new MonitoringLogDto();
        dto.setNote("ตรวจสอบแล้วปกติ");

        assertThatThrownBy(() -> changeRequestService.logMonitoring(cr.getChangeId(), dto, user("System Owner", Role.SYSTEM_OWNER)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void logMonitoring_recordsHistoryWithoutChangingStatus() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestMapper.toDto(cr)).thenReturn(new ChangeRequestResponseDto());

        MonitoringLogDto dto = new MonitoringLogDto();
        dto.setNote("ตรวจสอบแล้วปกติ");

        changeRequestService.logMonitoring(cr.getChangeId(), dto, actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.MONITORING);
        verify(statusHistoryService).record(cr, ChangeStatus.MONITORING, ChangeStatus.MONITORING, actor,
                "บันทึกการเฝ้าระวัง: ตรวจสอบแล้วปกติ");
    }

    @Test
    void reportMonitoringIssue_movesToInProgress() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(changeRequestMapper.toDto(cr)).thenReturn(new ChangeRequestResponseDto());

        MonitoringLogDto dto = new MonitoringLogDto();
        dto.setNote("พบค่าผิดปกติ");

        changeRequestService.reportMonitoringIssue(cr.getChangeId(), dto, actor);

        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.IN_PROGRESS);
    }

    @Test
    void acknowledge_setsFieldsAndRecordsHistory() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        User actor = user("มานี Service Owner", Role.SERVICE_OWNER);
        withSystem(cr, actor, actor);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(changeRequestMapper.toDto(cr)).thenReturn(new ChangeRequestResponseDto());

        changeRequestService.acknowledge(cr.getChangeId(), null, actor);

        assertThat(cr.getAcknowledgedBy()).isEqualTo(actor);
        assertThat(cr.getAcknowledgedAt()).isNotNull();
        verify(statusHistoryService).record(cr, ChangeStatus.CLOSED_SUCCESS, ChangeStatus.CLOSED_SUCCESS, actor,
                "ลงนามรับทราบผลการปิดคำร้อง");
    }

    @Test
    void acknowledge_whenAlreadyAcknowledged_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        cr.setAcknowledgedBy(user("คนอื่น", Role.SERVICE_OWNER));
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.acknowledge(cr.getChangeId(), null, user("มานี", Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ลงนามรับทราบแล้ว");
    }

    @Test
    void acknowledge_whenNotClosed_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.acknowledge(cr.getChangeId(), null, user("มานี", Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reviewImpactAnalysis_whenAlreadySigned_keepsFirstSignerAndDate() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User cm = user("ประธาน Change Manager", Role.CHANGE_MANAGER);
        User admin = user("ผู้ดูแลระบบ", Role.ADMIN);
        withSystem(cr, user("System Owner", Role.SYSTEM_OWNER), user("Service Owner", Role.SERVICE_OWNER));

        ImpactAnalyses impact = new ImpactAnalyses();
        impact.setImpactId(UUID.randomUUID());
        impact.setChangeRequest(cr);
        impact.setReviewedBy(cm);
        impact.setReviewedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        impact.setReviewNote("ทบทวนแล้ว");

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(impact));
        when(impactAnalysisRepository.save(impact)).thenReturn(impact);
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(impactAnalysisMapper.toDto(impact)).thenReturn(new ImpactAnalysisResponseDto());

        // ADMIN เรียกซ้ำ (ข้าม guard สถานะ) — ต้องไม่ทับผู้ลงนาม/วันที่/หมายเหตุเดิม
        ReviewImpactAnalysisDto dto = new ReviewImpactAnalysisDto();
        dto.setChangeType(ChangeType.MINOR);
        dto.setCodePrefix(ChangeCodePrefix.CHN);
        changeRequestService.reviewImpactAnalysis(cr.getChangeId(), dto, admin);

        assertThat(impact.getReviewedBy()).isEqualTo(cm);
        assertThat(impact.getReviewedAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(impact.getReviewNote()).isEqualTo("ทบทวนแล้ว");
    }

    @Test
    void submitImpactAnalysis_whenAlreadyAnalyzed_keepsFirstAnalyzer() {
        ChangeRequest cr = changeRequest(ChangeStatus.PENDING_REVIEW);
        User so = user("อรุณ System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, so, user("Service Owner", Role.SERVICE_OWNER));

        ImpactAnalyses existing = new ImpactAnalyses();
        existing.setImpactId(UUID.randomUUID());
        existing.setChangeRequest(cr);
        existing.setAnalyzedBy(so);

        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(cr);
        link.setUser(so);
        link.setDuty("ทดสอบ");

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(impactAnalysisRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(Optional.of(existing));
        when(changeRequestAssigneeRepository.findByChangeRequestChangeId(cr.getChangeId())).thenReturn(List.of(link));
        when(impactAnalysisRepository.save(existing)).thenReturn(existing);
        when(impactAnalysisMapper.toDto(existing)).thenReturn(new ImpactAnalysisResponseDto());

        User admin = user("ผู้ดูแลระบบ", Role.ADMIN);
        ImpactAnalysisDto dto = new ImpactAnalysisDto();
        dto.setHasBackupPlan(false);
        dto.setHasChangePlan(false);
        dto.setHasBackupPlan(false);
        dto.setHasRollBackPlan(false);
        dto.setKeepStatus(true); // โหมดแก้ไขของ ADMIN

        changeRequestService.submitImpactAnalysis(cr.getChangeId(), dto, admin);

        assertThat(existing.getAnalyzedBy()).isEqualTo(so);
    }

    @Test
    void cloneAsNew_copiesFieldsAndCreatesDraft() {
        ChangeRequest src = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        User actor = user("สมชาย ผู้ขอ", Role.REQUESTER);
        src.setRequester(actor);
        src.setChangeDetails("รายละเอียดเดิม");
        src.setChangeCode("CR-2026-0003");

        when(changeRequestRepository.findById(src.getChangeId())).thenReturn(Optional.of(src));
        when(changeRequestRepository.save(any(ChangeRequest.class))).thenAnswer(inv -> inv.getArgument(0));
        when(changeRequestMapper.toDto(any(ChangeRequest.class))).thenReturn(new ChangeRequestResponseDto());

        changeRequestService.cloneAsNew(src.getChangeId(), actor);

        ArgumentCaptor<ChangeRequest> captor = ArgumentCaptor.forClass(ChangeRequest.class);
        verify(changeRequestRepository).save(captor.capture());
        ChangeRequest copy = captor.getValue();
        assertThat(copy.getStatus()).isEqualTo(ChangeStatus.DRAFT);
        assertThat(copy.getRequester()).isEqualTo(actor);
        assertThat(copy.getChangeDetails()).isEqualTo("รายละเอียดเดิม");
        assertThat(copy.getChangeCode()).isNull();
    }
}
