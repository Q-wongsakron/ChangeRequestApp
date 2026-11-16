package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ApprovalDecisionDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ApprovalResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestClassifyDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ExecutionResultResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ImpactAnalysisDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.ImpactAnalysisResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.MonitoringLogDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.StatusHistoryResponseDto;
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
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import com.wongsakronDBD.ChangeRequest.mappers.ApprovalMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ChangeRequestMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ExecutionResultMapper;
import com.wongsakronDBD.ChangeRequest.mappers.ImpactAnalysisMapper;
import com.wongsakronDBD.ChangeRequest.repositories.ApprovalRepository;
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

    @InjectMocks
    private ChangeRequestServiceImpl changeRequestService;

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
    void getMyTasks_systemOwner_returnsSubmittedQueue() {
        User systemOwner = user("System Owner", Role.SYSTEM_OWNER);
        ChangeRequest submitted = changeRequest(ChangeStatus.SUBMITTED);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(submitted.getChangeId());
        dto.setStatus(ChangeStatus.SUBMITTED);

        when(changeRequestRepository.findByStatusAndSystemSystemOwn(ChangeStatus.SUBMITTED, systemOwner)).thenReturn(List.of(submitted));
        when(changeRequestMapper.toDto(submitted)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(systemOwner);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(ChangeStatus.SUBMITTED);
        verify(changeRequestRepository).findByStatusAndSystemSystemOwn(ChangeStatus.SUBMITTED, systemOwner);
    }

    @Test
    void getMyTasks_serviceOwner_includesClosedPendingAcknowledgment() {
        User serviceOwner = user("Service Owner", Role.SERVICE_OWNER);
        ChangeRequest closed = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(closed.getChangeId());
        dto.setStatus(ChangeStatus.CLOSED_SUCCESS);

        when(changeRequestRepository.findByStatusAndSystemServiceOwn(ChangeStatus.SCREENING, serviceOwner)).thenReturn(List.of());
        when(changeRequestRepository.findByStatusAndSystemServiceOwn(ChangeStatus.APPROVED, serviceOwner)).thenReturn(List.of());
        when(changeRequestRepository.findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus.CLOSED_SUCCESS, serviceOwner)).thenReturn(List.of(closed));
        when(changeRequestRepository.findByStatusAndAcknowledgedByIsNullAndSystemServiceOwn(ChangeStatus.CLOSED_FAILED, serviceOwner)).thenReturn(List.of());
        when(changeRequestMapper.toDto(closed)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(serviceOwner);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo(ChangeStatus.CLOSED_SUCCESS);
    }

    @Test
    void getMyTasks_assignee_returnsAssignedRequests() {
        User assignee = user("สมปอง", Role.ASSIGNEE);
        ChangeRequest assigned = changeRequest(ChangeStatus.APPROVED);
        ChangeRequestResponseDto dto = new ChangeRequestResponseDto();
        dto.setChangeId(assigned.getChangeId());
        dto.setStatus(ChangeStatus.APPROVED);

        when(changeRequestRepository.findByChangeRequestAssigneesUserId(assignee.getId())).thenReturn(List.of(assigned));
        when(changeRequestMapper.toDto(assigned)).thenReturn(dto);

        List<ChangeRequestResponseDto> result = changeRequestService.getMyTasks(assignee);

        assertThat(result).hasSize(1);
        verify(changeRequestRepository).findByChangeRequestAssigneesUserId(assignee.getId());
        verify(changeRequestRepository, never()).findByStatus(any());
    }

    @Test
    void getStatusHistory_mapsTimelineEntries() {
        UUID id = UUID.randomUUID();
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        cr.setChangeId(id);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        LocalDateTime changedAt = LocalDateTime.now();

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

        List<StatusHistoryResponseDto> result = changeRequestService.getStatusHistory(id);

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

        assertThatThrownBy(() -> changeRequestService.getStatusHistory(id))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("ไม่พบคำร้อง");
    }

    @Test
    void classify_majorOrEmergency_setsCabApprovalFlag() {
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);

        ChangeRequestClassifyDto dto = new ChangeRequestClassifyDto();
        dto.setImpactLevel(ImpactLevel.HIGH);
        dto.setChangeType(ChangeType.MAJOR);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(changeRequestMapper.toDto(cr)).thenReturn(new ChangeRequestResponseDto());

        changeRequestService.classify(cr.getChangeId(), dto, actor);

        assertThat(cr.getRequiresCabApproval()).isTrue();
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);
    }

    @Test
    void classify_minor_doesNotRequireCab() {
        ChangeRequest cr = changeRequest(ChangeStatus.SUBMITTED);
        User actor = user("System Owner", Role.SYSTEM_OWNER);
        withSystem(cr, actor, actor);

        ChangeRequestClassifyDto dto = new ChangeRequestClassifyDto();
        dto.setImpactLevel(ImpactLevel.LOW);
        dto.setChangeType(ChangeType.MINOR);

        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));
        when(changeRequestRepository.save(cr)).thenReturn(cr);
        when(changeRequestMapper.toDto(cr)).thenReturn(new ChangeRequestResponseDto());

        changeRequestService.classify(cr.getChangeId(), dto, actor);

        assertThat(cr.getRequiresCabApproval()).isFalse();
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
        assertThat(cr.getStatus()).isEqualTo(ChangeStatus.SCREENING);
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

        changeRequestService.acknowledge(cr.getChangeId(), actor);

        assertThat(cr.getAcknowledgedBy()).isEqualTo(actor);
        assertThat(cr.getAcknowledgedAt()).isNotNull();
        verify(statusHistoryService).record(cr, ChangeStatus.CLOSED_SUCCESS, ChangeStatus.CLOSED_SUCCESS, actor,
                "Service Owner ลงนามรับทราบผลการปิดคำร้อง");
    }

    @Test
    void acknowledge_whenAlreadyAcknowledged_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.CLOSED_SUCCESS);
        cr.setAcknowledgedBy(user("คนอื่น", Role.SERVICE_OWNER));
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.acknowledge(cr.getChangeId(), user("มานี", Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ลงนามรับทราบแล้ว");
    }

    @Test
    void acknowledge_whenNotClosed_isRejected() {
        ChangeRequest cr = changeRequest(ChangeStatus.MONITORING);
        when(changeRequestRepository.findById(cr.getChangeId())).thenReturn(Optional.of(cr));

        assertThatThrownBy(() -> changeRequestService.acknowledge(cr.getChangeId(), user("มานี", Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalStateException.class);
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
