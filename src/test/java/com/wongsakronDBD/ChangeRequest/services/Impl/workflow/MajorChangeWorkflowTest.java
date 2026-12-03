package com.wongsakronDBD.ChangeRequest.services.Impl.workflow;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.UserRole;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MajorChangeWorkflowTest {

    private final MajorChangeWorkflow workflow = new MajorChangeWorkflow();

    private User user(Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername("u");
        List<UserRole> rs = new ArrayList<>();
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            rs.add(ur);
        }
        u.setRoles(rs);
        return u;
    }

    private ChangeRequest cr(ChangeType type, ChangeStatus status) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeType(type);
        c.setStatus(status);
        return c;
    }

    @Test
    void appliesOnlyForMajor() {
        assertThat(workflow.applies(cr(ChangeType.MAJOR, ChangeStatus.SCREENING))).isTrue();
        assertThat(workflow.applies(cr(ChangeType.MINOR, ChangeStatus.SCREENING))).isFalse();
        assertThat(workflow.applies(cr(ChangeType.STANDARD, ChangeStatus.IN_PROGRESS))).isFalse();
        assertThat(workflow.applies(cr(ChangeType.EMERGENCY, ChangeStatus.SCREENING))).isFalse();
    }

    @Test
    void initialStatusIsCabMeetingScheduled() {
        assertThat(workflow.initialStatus()).isEqualTo(ChangeStatus.CAB_MEETING_SCHEDULED);
    }

    @Test
    void rolePermissionsPerAction() {
        User cm = user(Role.CHANGE_MANAGER);
        User so = user(Role.SYSTEM_OWNER);
        User cab = user(Role.CAB);
        User asg = user(Role.ASSIGNEE);
        User requester = user(Role.REQUESTER);

        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.SCHEDULE_MEETING, cm)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.SCHEDULE_MEETING, so)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.RECORD_ANALYSIS, so)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.SUBMIT_REVIEW, so)).isFalse();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.CAB_DECISION, cab)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.CAB_DECISION, cm)).isFalse();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.RECORD_RESULT, asg)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.CAB_ACK, cab)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.SAVE_PLAN, requester)).isFalse();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.CANCEL, requester)).isTrue();
        assertThat(workflow.roleAllowed(MajorChangeWorkflow.Action.CANCEL, asg)).isFalse();
    }

    @Test
    void validTransitionsOnly() {
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.RECORD_ANALYSIS,
                ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING)).isTrue();
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.SUBMIT_REVIEW,
                ChangeStatus.PLAN_PREPARATION, ChangeStatus.CAB_REVIEW)).isTrue();
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.CAB_DECISION,
                ChangeStatus.CAB_REVIEW, ChangeStatus.IMPLEMENTING)).isTrue();
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.CAB_DECISION,
                ChangeStatus.CAB_REVIEW, ChangeStatus.REJECTED)).isTrue();
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.RECORD_RESULT,
                ChangeStatus.IMPLEMENTING, ChangeStatus.ROLLED_BACK)).isTrue();
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.CAB_ACK,
                ChangeStatus.AWAITING_CAB_ACK, ChangeStatus.CLOSED_SUCCESS)).isTrue();
        // ผิดตาราง
        assertThat(workflow.canTransition(MajorChangeWorkflow.Action.SUBMIT_REVIEW,
                ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_REVIEW)).isFalse();
        assertThat(workflow.canFrom(MajorChangeWorkflow.Action.CAB_ACK, ChangeStatus.MONITORING)).isFalse();
    }

    @Test
    void targetsResolved() {
        assertThat(workflow.targets(MajorChangeWorkflow.Action.CAB_DECISION, ChangeStatus.CAB_REVIEW))
                .containsExactlyInAnyOrder(ChangeStatus.IMPLEMENTING, ChangeStatus.PLAN_PREPARATION, ChangeStatus.REJECTED);
        assertThat(workflow.singleTarget(MajorChangeWorkflow.Action.RECORD_MINUTES, ChangeStatus.CAB_ANALYZING))
                .contains(ChangeStatus.PLAN_PREPARATION);
    }
}
