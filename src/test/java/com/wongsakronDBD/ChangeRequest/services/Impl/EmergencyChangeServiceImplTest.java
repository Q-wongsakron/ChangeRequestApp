package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.emergency.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.services.Impl.workflow.EmergencyChangeWorkflow;
import com.wongsakronDBD.ChangeRequest.util.WorkingDayCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmergencyChangeServiceImplTest {

    @Mock private ChangeRequestRepository changeRequestRepository;
    @Mock private EmergencyPlanRepository planRepository;
    @Mock private ChangeRequestAssigneeRepository assigneeRepository;
    @Mock private ApprovalRepository approvalRepository;
    @Mock private ExecutionResultRepository executionResultRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private StatusHistoryService statusHistoryService;
    @Mock private ChangeRequestService changeRequestService;

    private final EmergencyChangeWorkflow workflow = new EmergencyChangeWorkflow();
    private final WorkingDayCalculator workingDays = new WorkingDayCalculator("");
    private EmergencyChangeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EmergencyChangeServiceImpl(changeRequestRepository, planRepository, assigneeRepository,
                approvalRepository, executionResultRepository, attachmentRepository, userRepository,
                statusHistoryService, workflow, changeRequestService, workingDays);
    }

    private User user(Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername("u" + UUID.randomUUID().toString().substring(0, 4));
        u.setFullName("T");
        u.setRoles(new ArrayList<>());
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            u.getRoles().add(ur);
        }
        return u;
    }

    private ChangeRequest cr(ChangeStatus status) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeType(ChangeType.EMERGENCY);
        c.setStatus(status);
        return c;
    }

    private void stub(ChangeRequest c) {
        when(changeRequestRepository.findById(c.getChangeId())).thenReturn(Optional.of(c));
        when(changeRequestRepository.save(c)).thenReturn(c);
        when(changeRequestService.canView(eq(c.getChangeId()), any())).thenReturn(true);
        when(changeRequestService.getById(eq(c.getChangeId()), any())).thenReturn(new ChangeRequestResponseDto());
    }

    private void assign(ChangeRequest c, User a) {
        ChangeRequestAssignee link = new ChangeRequestAssignee();
        link.setChangeRequest(c);
        link.setUser(a);
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of(link));
    }

    private void stubPlan(ChangeRequest c, EmergencyPlan p) {
        when(planRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(c.getChangeId())).thenReturn(Optional.ofNullable(p));
        when(planRepository.findByChangeRequestChangeIdOrderByRoundAsc(c.getChangeId()))
                .thenAnswer(i -> p == null ? List.of() : List.of(p));
        when(planRepository.save(any(EmergencyPlan.class))).thenAnswer(i -> i.getArgument(0));
    }

    private EmergencyPlan fullPlan(ChangeRequest c) {
        EmergencyPlan p = new EmergencyPlan();
        p.setChangeRequest(c);
        p.setRound(1);
        p.setAffectedSystems("ระบบ A");
        p.setRisks("ต่ำ");
        p.setMitigationMeasures("สำรอง");
        return p;
    }

    @Test
    void nonEmergency_rejected() {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeType(ChangeType.MINOR);
        when(changeRequestRepository.findById(c.getChangeId())).thenReturn(Optional.of(c));
        assertThatThrownBy(() -> service.startPlan(c.getChangeId(), user(Role.ASSIGNEE)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ไม่ใช่ประเภท Emergency");
    }

    @Test
    void declare_requiresAssignee_andSetsDeclared() {
        ChangeRequest c = cr(ChangeStatus.EMERGENCY_ASSIGNED);
        stub(c);
        assertThatThrownBy(() -> service.declare(c.getChangeId(), new EmergencyDeclareDto(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalArgumentException.class);

        User asg = user(Role.ASSIGNEE);
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of());
        when(userRepository.findById(asg.getId())).thenReturn(Optional.of(asg));
        EmergencyDeclareDto dto = new EmergencyDeclareDto();
        EmergencyDeclareDto.Assignee a = new EmergencyDeclareDto.Assignee();
        a.setUserId(asg.getId());
        dto.setAssignees(List.of(a));
        service.declare(c.getChangeId(), dto, user(Role.CHANGE_MANAGER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.EMERGENCY_ASSIGNED);
        assertThat(c.getEmergencyDeclaredBy()).isNotNull();
    }

    @Test
    void startImplement_setsBackfillDue() {
        ChangeRequest c = cr(ChangeStatus.EMERGENCY_ASSIGNED);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        service.startImplement(c.getChangeId(), asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.IMPLEMENTING);
        assertThat(c.getImplementationStartedAt()).isNotNull();
        assertThat(c.getBackfillDueAt()).isNotNull();
    }

    @Test
    void startImplement_wrongRole_denied() {
        ChangeRequest c = cr(ChangeStatus.EMERGENCY_ASSIGNED);
        stub(c);
        assertThatThrownBy(() -> service.startImplement(c.getChangeId(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void recordResult_failThenRevise() {
        ChangeRequest c = cr(ChangeStatus.IMPLEMENTING);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(i -> i.getArgument(0));
        EmergencyResultDto dto = new EmergencyResultDto();
        dto.setSuccess(false);
        dto.setFailureReason("ล่ม");
        dto.setRollbackPerformed(true);
        dto.setExecutionDate(LocalDate.now());
        service.recordResult(c.getChangeId(), dto, asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.ROLLED_BACK);

        stubPlan(c, fullPlan(c));
        service.revisePlan(c.getChangeId(), asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.PLAN_PREPARATION);
    }

    @Test
    void recordResult_notAssigned_denied() {
        ChangeRequest c = cr(ChangeStatus.IMPLEMENTING);
        stub(c);
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of());
        EmergencyResultDto dto = new EmergencyResultDto();
        dto.setSuccess(true);
        dto.setExecutionDate(LocalDate.now());
        assertThatThrownBy(() -> service.recordResult(c.getChangeId(), dto, user(Role.ASSIGNEE)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void closeMonitoring_requiresImpact_andThreeDays() {
        ChangeRequest c = cr(ChangeStatus.MONITORING);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        c.setImpactLevel(ImpactLevel.HIGH);
        when(executionResultRepository.findByChangeRequestChangeId(c.getChangeId()))
                .thenReturn(List.of(exec(LocalDate.now().minusDays(10), "ok")));

        stubPlan(c, new EmergencyPlan()); // ไม่มีผลกระทบ
        assertThatThrownBy(() -> service.closeMonitoring(c.getChangeId(), new EmergencyReviewDto(), asg))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ผลวิเคราะห์ผลกระทบ");

        // ผลกระทบครบ แต่ยังไม่ครบ 3 วันทำการ
        stubPlan(c, fullPlan(c));
        when(executionResultRepository.findByChangeRequestChangeId(c.getChangeId()))
                .thenReturn(List.of(exec(LocalDate.now(), "ok")));
        assertThatThrownBy(() -> service.closeMonitoring(c.getChangeId(), new EmergencyReviewDto(), asg))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ปิดได้เร็วที่สุด");

        // วันที่ผ่านมานานพอ → OK
        when(executionResultRepository.findByChangeRequestChangeId(c.getChangeId()))
                .thenReturn(List.of(exec(LocalDate.now().minusDays(10), "ok")));
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(i -> i.getArgument(0));
        service.closeMonitoring(c.getChangeId(), new EmergencyReviewDto(), asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.AWAITING_ACK);
    }

    @Test
    void approve_serviceOwnerOnly_andRetroactiveNeedsLetter() {
        ChangeRequest c = cr(ChangeStatus.AWAITING_ACK);
        c.setImplementationStartedAt(java.time.LocalDateTime.now().minusDays(1));
        stub(c);
        EmergencyApproveDto dto = new EmergencyApproveDto();
        dto.setDecision(ApprovalDecision.APPROVED);

        assertThatThrownBy(() -> service.approve(c.getChangeId(), dto, user(Role.CHANGE_MANAGER)))
                .isInstanceOf(AccessDeniedException.class);

        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(c.getChangeId(), AttachmentCategory.APPROVAL_LETTER)).thenReturn(false);
        assertThatThrownBy(() -> service.approve(c.getChangeId(), dto, user(Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("APPROVAL_LETTER");
    }

    @Test
    void approve_rejectBeforeImplementing_goesRejected() {
        ChangeRequest c = cr(ChangeStatus.EMERGENCY_ASSIGNED);
        stub(c);
        EmergencyApproveDto dto = new EmergencyApproveDto();
        dto.setDecision(ApprovalDecision.REJECTED);
        dto.setReason("ไม่อนุมัติ");
        service.approve(c.getChangeId(), dto, user(Role.SERVICE_OWNER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.REJECTED);
    }

    @Test
    void svAcknowledge_requiresApproval() {
        ChangeRequest c = cr(ChangeStatus.AWAITING_ACK);
        stub(c);
        when(approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(c.getChangeId())).thenReturn(List.of());
        assertThatThrownBy(() -> service.svAcknowledge(c.getChangeId(), new EmergencyReviewDto(), user(Role.SERVICE_OWNER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("อนุมัติ");

        Approvals ap = new Approvals();
        ap.setDecision(ApprovalDecision.APPROVED);
        ap.setRetroactive(false);
        when(approvalRepository.findByChangeRequestChangeIdOrderByDecidedAtAsc(c.getChangeId())).thenReturn(List.of(ap));
        service.svAcknowledge(c.getChangeId(), new EmergencyReviewDto(), user(Role.SERVICE_OWNER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CLOSED_SUCCESS);
    }

    @Test
    void cancel_requesterOnly_withReason() {
        ChangeRequest c = cr(ChangeStatus.SUBMITTED);
        User req = user(Role.REQUESTER);
        c.setRequester(req);
        stub(c);
        EmergencyCancelDto dto = new EmergencyCancelDto();
        assertThatThrownBy(() -> service.cancel(c.getChangeId(), dto, req))
                .isInstanceOf(IllegalArgumentException.class);
        dto.setReason("ไม่ดำเนินการ");
        service.cancel(c.getChangeId(), dto, req);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CANCELLED);
    }

    private ExecutionResults exec(LocalDate date, String notes) {
        ExecutionResults e = new ExecutionResults();
        e.setSuccess(true);
        e.setExecutionDate(date);
        e.setNotes(notes);
        e.setRollbackPerformed(false);
        return e;
    }
}
