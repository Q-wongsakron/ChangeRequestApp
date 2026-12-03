package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ChangeRequestResponseDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.major.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import com.wongsakronDBD.ChangeRequest.repositories.*;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.StatusHistoryService;
import com.wongsakronDBD.ChangeRequest.services.Impl.workflow.MajorChangeWorkflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalTime;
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
class MajorChangeServiceImplTest {

    @Mock private ChangeRequestRepository changeRequestRepository;
    @Mock private ChangeMeetingRepository changeMeetingRepository;
    @Mock private ImpactAnalysisRepository impactAnalysisRepository;
    @Mock private ChangeRequestAssigneeRepository assigneeRepository;
    @Mock private ApprovalRepository approvalRepository;
    @Mock private ExecutionResultRepository executionResultRepository;
    @Mock private MajorPlanRepository majorPlanRepository;
    @Mock private AttachmentRepository attachmentRepository;
    @Mock private UserRepository userRepository;
    @Mock private StatusHistoryService statusHistoryService;
    @Mock private ChangeRequestService changeRequestService;

    private final MajorChangeWorkflow workflow = new MajorChangeWorkflow();
    private MajorChangeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MajorChangeServiceImpl(changeRequestRepository, changeMeetingRepository,
                impactAnalysisRepository, assigneeRepository, approvalRepository, executionResultRepository,
                majorPlanRepository, attachmentRepository, userRepository, statusHistoryService, workflow,
                changeRequestService);
    }

    private User user(Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername("u" + UUID.randomUUID().toString().substring(0, 4));
        u.setFullName("Test");
        u.setRoles(new ArrayList<>());
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            u.getRoles().add(ur);
        }
        return u;
    }

    private ChangeRequest cr(ChangeType type, ChangeStatus status) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeType(type);
        c.setStatus(status);
        return c;
    }

    private void stub(ChangeRequest c) {
        when(changeRequestRepository.findById(c.getChangeId())).thenReturn(Optional.of(c));
        when(changeRequestRepository.save(c)).thenReturn(c);
        when(changeRequestService.canView(eq(c.getChangeId()), any())).thenReturn(true);
        when(changeRequestService.getById(eq(c.getChangeId()), any())).thenReturn(new ChangeRequestResponseDto());
    }

    /** จำลองมี Assignee ที่ถูกมอบหมายแล้ว (สำหรับ recordResult/close) */
    private void assign(ChangeRequest c, User assignee) {
        ChangeRequestAssignee a = new ChangeRequestAssignee();
        a.setChangeRequest(c);
        a.setUser(assignee);
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of(a));
    }

    private MajorPlan fullPlan(ChangeRequest c) {
        MajorPlan p = new MajorPlan();
        p.setChangeRequest(c);
        p.setRound(1);
        p.setHasChangePlan(true);
        p.setChangePlanDetail("แผน");
        p.setHasRollbackPlan(true);
        p.setRollbackPlanDetail("แผนกู้คืน");
        return p;
    }

    private void stubPlan(ChangeRequest c, MajorPlan p) {
        when(majorPlanRepository.findFirstByChangeRequestChangeIdOrderByRoundDesc(c.getChangeId()))
                .thenReturn(Optional.ofNullable(p));
        when(majorPlanRepository.findByChangeRequestChangeIdOrderByRoundAsc(c.getChangeId()))
                .thenAnswer(i -> p == null ? List.of() : List.of(p));
        when(majorPlanRepository.save(any(MajorPlan.class))).thenAnswer(i -> i.getArgument(0));
    }

    /* ============================ tests ============================ */

    @Test
    void nonMajor_isRejected() {
        ChangeRequest c = cr(ChangeType.MINOR, ChangeStatus.SCREENING);
        when(changeRequestRepository.findById(c.getChangeId())).thenReturn(Optional.of(c));
        assertThatThrownBy(() -> service.scheduleMeeting(c.getChangeId(), new MajorMeetingDto(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ไม่ใช่ประเภท Major");
    }

    @Test
    void scheduleMeeting_requiresDateTimeLocation() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_MEETING_SCHEDULED);
        stub(c);
        assertThatThrownBy(() -> service.scheduleMeeting(c.getChangeId(), new MajorMeetingDto(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("วัน เวลา และสถานที่");
    }

    @Test
    void scheduleMeeting_bySystemOwner_allowed() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_MEETING_SCHEDULED);
        stub(c);
        when(changeMeetingRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.empty());
        when(changeMeetingRepository.save(any(ChangeMeeting.class))).thenAnswer(i -> i.getArgument(0));
        MajorMeetingDto dto = new MajorMeetingDto();
        dto.setMeetingDate(LocalDate.of(2026, 1, 10));
        dto.setMeetingTime(LocalTime.of(10, 0));
        dto.setLocation("ห้อง CAB");
        service.scheduleMeeting(c.getChangeId(), dto, user(Role.SYSTEM_OWNER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CAB_MEETING_SCHEDULED);
    }

    @Test
    void recordAnalysis_requiresFieldsAndAssignee() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_MEETING_SCHEDULED);
        c.setImpactLevel(ImpactLevel.HIGH);
        stub(c);
        MajorAnalysisDto dto = new MajorAnalysisDto();
        dto.setAffectedSystems("ระบบ A");
        assertThatThrownBy(() -> service.recordAnalysis(c.getChangeId(), dto, user(Role.SYSTEM_OWNER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ผลวิเคราะห์ผลกระทบ");
    }

    @Test
    void recordAnalysis_requiresImpactLevel() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_MEETING_SCHEDULED);
        stub(c);
        User asg = user(Role.ASSIGNEE);
        when(impactAnalysisRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.empty());
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(i -> i.getArgument(0));
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of());
        when(userRepository.findById(asg.getId())).thenReturn(Optional.of(asg));
        MajorAnalysisDto dto = new MajorAnalysisDto();
        dto.setAffectedSystems("a"); dto.setRisks("r"); dto.setMitigationMeasures("m");
        MajorAnalysisDto.Assignee a = new MajorAnalysisDto.Assignee();
        a.setUserId(asg.getId());
        dto.setAssignees(List.of(a));
        assertThatThrownBy(() -> service.recordAnalysis(c.getChangeId(), dto, user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("impactLevel");
    }

    @Test
    void recordAnalysis_happy_movesToCabAnalyzing() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_MEETING_SCHEDULED);
        c.setImpactLevel(ImpactLevel.HIGH);
        stub(c);
        User asg = user(Role.ASSIGNEE);
        when(impactAnalysisRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.empty());
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(i -> i.getArgument(0));
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of());
        when(userRepository.findById(asg.getId())).thenReturn(Optional.of(asg));
        MajorAnalysisDto dto = new MajorAnalysisDto();
        dto.setAffectedSystems("a"); dto.setRisks("r"); dto.setMitigationMeasures("m");
        MajorAnalysisDto.Assignee a = new MajorAnalysisDto.Assignee();
        a.setUserId(asg.getId());
        dto.setAssignees(List.of(a));
        service.recordAnalysis(c.getChangeId(), dto, user(Role.CHANGE_MANAGER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CAB_ANALYZING);
    }

    @Test
    void recordMinutes_movesToPlanPreparation() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_ANALYZING);
        stub(c);
        when(changeMeetingRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.empty());
        when(changeMeetingRepository.save(any(ChangeMeeting.class))).thenAnswer(i -> i.getArgument(0));
        when(majorPlanRepository.findByChangeRequestChangeIdOrderByRoundAsc(c.getChangeId())).thenReturn(List.of());
        when(majorPlanRepository.save(any(MajorPlan.class))).thenAnswer(i -> i.getArgument(0));
        MajorMinutesDto dto = new MajorMinutesDto();
        dto.setMinutes("ที่ประชุมเห็นชอบ");
        service.recordMinutes(c.getChangeId(), dto, user(Role.CHANGE_MANAGER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.PLAN_PREPARATION);
    }

    @Test
    void submitForCabReview_requiresMeetingMinutesFile() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.PLAN_PREPARATION);
        stub(c);
        stubPlan(c, fullPlan(c));
        when(impactAnalysisRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.of(fullIa(c)));
        assign(c, user(Role.ASSIGNEE));
        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(c.getChangeId(), AttachmentCategory.MEETING_MINUTES)).thenReturn(false);
        assertThatThrownBy(() -> service.submitForCabReview(c.getChangeId(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("MEETING_MINUTES");
    }

    @Test
    void submitForCabReview_requiresChangePlanFileWhenTicked() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.PLAN_PREPARATION);
        stub(c);
        stubPlan(c, fullPlan(c));
        when(impactAnalysisRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.of(fullIa(c)));
        assign(c, user(Role.ASSIGNEE));
        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(c.getChangeId(), AttachmentCategory.MEETING_MINUTES)).thenReturn(true);
        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(c.getChangeId(), AttachmentCategory.CHANGE_PLAN)).thenReturn(false);
        assertThatThrownBy(() -> service.submitForCabReview(c.getChangeId(), user(Role.CHANGE_MANAGER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CHANGE_PLAN");
    }

    @Test
    void submitForCabReview_happy() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.PLAN_PREPARATION);
        stub(c);
        stubPlan(c, fullPlan(c));
        when(impactAnalysisRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(Optional.of(fullIa(c)));
        when(impactAnalysisRepository.save(any(ImpactAnalyses.class))).thenAnswer(i -> i.getArgument(0));
        assign(c, user(Role.ASSIGNEE));
        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(eq(c.getChangeId()), any())).thenReturn(true);
        service.submitForCabReview(c.getChangeId(), user(Role.CHANGE_MANAGER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CAB_REVIEW);
    }

    @Test
    void cabDecision_reject_requiresReason_andLoops() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_REVIEW);
        stub(c);
        when(approvalRepository.save(any(Approvals.class))).thenAnswer(i -> i.getArgument(0));
        stubPlan(c, fullPlan(c));
        MajorDecisionDto noReason = new MajorDecisionDto();
        noReason.setDecision(ApprovalDecision.REJECTED);
        assertThatThrownBy(() -> service.cabDecision(c.getChangeId(), noReason, user(Role.CAB)))
                .isInstanceOf(IllegalArgumentException.class);
        MajorDecisionDto dto = new MajorDecisionDto();
        dto.setDecision(ApprovalDecision.REJECTED);
        dto.setReason("ขอปรับแผน");
        service.cabDecision(c.getChangeId(), dto, user(Role.CAB));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.PLAN_PREPARATION);
    }

    @Test
    void cabDecision_approve_thenRejectTerminate() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_REVIEW);
        stub(c);
        when(approvalRepository.save(any(Approvals.class))).thenAnswer(i -> i.getArgument(0));
        MajorDecisionDto dto = new MajorDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);
        service.cabDecision(c.getChangeId(), dto, user(Role.CAB));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.IMPLEMENTING);

        ChangeRequest c2 = cr(ChangeType.MAJOR, ChangeStatus.CAB_REVIEW);
        stub(c2);
        MajorDecisionDto t = new MajorDecisionDto();
        t.setDecision(ApprovalDecision.REJECTED);
        t.setReason("ยุติ");
        t.setTerminate(true);
        service.cabDecision(c2.getChangeId(), t, user(Role.CAB));
        assertThat(c2.getStatus()).isEqualTo(ChangeStatus.REJECTED);
    }

    @Test
    void cabDecision_wrongRole_denied() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.CAB_REVIEW);
        stub(c);
        MajorDecisionDto dto = new MajorDecisionDto();
        dto.setDecision(ApprovalDecision.APPROVED);
        assertThatThrownBy(() -> service.cabDecision(c.getChangeId(), dto, user(Role.CHANGE_MANAGER)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void recordResult_notAssigned_denied() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.IMPLEMENTING);
        stub(c);
        when(assigneeRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of());
        MajorResultDto dto = new MajorResultDto();
        dto.setSuccess(true);
        dto.setExecutionDate(LocalDate.now());
        assertThatThrownBy(() -> service.recordResult(c.getChangeId(), dto, user(Role.ASSIGNEE)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void recordResult_failWithRollback_thenRevise() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.IMPLEMENTING);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(i -> i.getArgument(0));
        stubPlan(c, fullPlan(c));
        MajorResultDto dto = new MajorResultDto();
        dto.setSuccess(false);
        dto.setFailureReason("ล่ม");
        dto.setRollbackPerformed(true);
        dto.setExecutionDate(LocalDate.now());
        service.recordResult(c.getChangeId(), dto, asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.ROLLED_BACK);

        service.revisePlan(c.getChangeId(), user(Role.CHANGE_MANAGER));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.PLAN_PREPARATION);
    }

    @Test
    void recordResult_failWithoutRollback_closedFailed() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.IMPLEMENTING);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(i -> i.getArgument(0));
        MajorResultDto dto = new MajorResultDto();
        dto.setSuccess(false);
        dto.setFailureReason("ล่ม");
        dto.setRollbackPerformed(false);
        dto.setExecutionDate(LocalDate.now());
        service.recordResult(c.getChangeId(), dto, asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CLOSED_FAILED);
    }

    @Test
    void recordResult_success_thenCloseAndCabAck() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.IMPLEMENTING);
        User asg = user(Role.ASSIGNEE);
        stub(c);
        assign(c, asg);
        when(executionResultRepository.save(any(ExecutionResults.class))).thenAnswer(i -> i.getArgument(0));
        MajorResultDto dto = new MajorResultDto();
        dto.setSuccess(true);
        dto.setExecutionDate(LocalDate.now());
        dto.setNotes("สำเร็จ");
        service.recordResult(c.getChangeId(), dto, asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.MONITORING);

        ExecutionResults saved = new ExecutionResults();
        saved.setSuccess(true);
        saved.setNotes("สำเร็จ");
        saved.setRollbackPerformed(false);
        when(executionResultRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of(saved));
        service.closeAfterMonitoring(c.getChangeId(), new MajorCloseDto(), asg);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.AWAITING_CAB_ACK);

        when(approvalRepository.save(any(Approvals.class))).thenAnswer(i -> i.getArgument(0));
        service.cabAcknowledge(c.getChangeId(), new MajorCloseDto(), user(Role.CAB));
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CLOSED_SUCCESS);
    }

    @Test
    void cabAcknowledge_testWithoutFile_rejected() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.AWAITING_CAB_ACK);
        stub(c);
        ExecutionResults saved = new ExecutionResults();
        saved.setSuccess(true);
        saved.setNotes("ok");
        saved.setTestByOwnerPerformed(true);
        when(executionResultRepository.findByChangeRequestChangeId(c.getChangeId())).thenReturn(List.of(saved));
        when(attachmentRepository.existsByChangeRequestChangeIdAndCategory(c.getChangeId(), AttachmentCategory.TEST_RESULT)).thenReturn(false);
        assertThatThrownBy(() -> service.cabAcknowledge(c.getChangeId(), new MajorCloseDto(), user(Role.CAB)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TEST_RESULT");
    }

    @Test
    void cancel_requiresReason_andRole() {
        ChangeRequest c = cr(ChangeType.MAJOR, ChangeStatus.PLAN_PREPARATION);
        User requester = user(Role.REQUESTER);
        c.setRequester(requester);
        stub(c);
        MajorCancelDto dto = new MajorCancelDto();
        assertThatThrownBy(() -> service.cancel(c.getChangeId(), dto, requester))
                .isInstanceOf(IllegalArgumentException.class);
        dto.setReason("ไม่ดำเนินการต่อ");
        service.cancel(c.getChangeId(), dto, requester);
        assertThat(c.getStatus()).isEqualTo(ChangeStatus.CANCELLED);

        ChangeRequest c2 = cr(ChangeType.MAJOR, ChangeStatus.PLAN_PREPARATION);
        stub(c2);
        assertThatThrownBy(() -> service.cancel(c2.getChangeId(), dto, user(Role.ASSIGNEE)))
                .isInstanceOf(AccessDeniedException.class);
    }

    private ImpactAnalyses fullIa(ChangeRequest c) {
        ImpactAnalyses ia = new ImpactAnalyses();
        ia.setChangeRequest(c);
        ia.setAffectedSystems("ระบบ A");
        ia.setRisks("ความเสี่ยงต่ำ");
        ia.setMitigationMeasures("สำรองข้อมูล");
        return ia;
    }
}
