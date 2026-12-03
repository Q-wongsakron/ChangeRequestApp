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

class EmergencyChangeWorkflowTest {

    private final EmergencyChangeWorkflow workflow = new EmergencyChangeWorkflow();

    private User user(Role... roles) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setRoles(new ArrayList<>());
        for (Role r : roles) {
            UserRole ur = new UserRole();
            ur.setUser(u);
            ur.setRole(r);
            u.getRoles().add(ur);
        }
        return u;
    }

    private ChangeRequest cr(ChangeType t, ChangeStatus s) {
        ChangeRequest c = new ChangeRequest();
        c.setChangeId(UUID.randomUUID());
        c.setChangeType(t);
        c.setStatus(s);
        return c;
    }

    @Test
    void appliesOnlyForEmergency() {
        assertThat(workflow.applies(cr(ChangeType.EMERGENCY, ChangeStatus.SUBMITTED))).isTrue();
        assertThat(workflow.applies(cr(ChangeType.MINOR, ChangeStatus.SUBMITTED))).isFalse();
        assertThat(workflow.applies(cr(ChangeType.MAJOR, ChangeStatus.SUBMITTED))).isFalse();
        assertThat(workflow.applies(cr(ChangeType.STANDARD, ChangeStatus.IN_PROGRESS))).isFalse();
    }

    @Test
    void initialStatus() {
        assertThat(workflow.initialStatus()).isEqualTo(ChangeStatus.EMERGENCY_ASSIGNED);
    }

    @Test
    void roles() {
        User cm = user(Role.CHANGE_MANAGER);
        User so = user(Role.SYSTEM_OWNER);
        User asg = user(Role.ASSIGNEE);
        User sv = user(Role.SERVICE_OWNER);
        User cab = user(Role.CAB);
        User req = user(Role.REQUESTER);

        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.DECLARE, cm)).isTrue();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.DECLARE, so)).isTrue();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.START_IMPLEMENT, asg)).isTrue();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.START_IMPLEMENT, cm)).isFalse();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.SV_ACK, sv)).isTrue();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.SV_ACK, so)).isFalse();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.CANCEL, req)).isTrue();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.CANCEL, cab)).isFalse();
        assertThat(workflow.roleAllowed(EmergencyChangeWorkflow.Action.SAVE_PLAN, cab)).isFalse();
    }

    @Test
    void transitionsInTableOnly() {
        assertThat(workflow.canTransition(EmergencyChangeWorkflow.Action.START_IMPLEMENT,
                ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.IMPLEMENTING)).isTrue();
        assertThat(workflow.canTransition(EmergencyChangeWorkflow.Action.START_PLAN,
                ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.PLAN_PREPARATION)).isTrue();
        assertThat(workflow.canTransition(EmergencyChangeWorkflow.Action.RECORD_RESULT,
                ChangeStatus.IMPLEMENTING, ChangeStatus.ROLLED_BACK)).isTrue();
        assertThat(workflow.canTransition(EmergencyChangeWorkflow.Action.SV_ACK,
                ChangeStatus.AWAITING_ACK, ChangeStatus.CLOSED_SUCCESS)).isTrue();
        // ผิดตาราง
        assertThat(workflow.canTransition(EmergencyChangeWorkflow.Action.START_IMPLEMENT,
                ChangeStatus.PLAN_PREPARATION, ChangeStatus.IMPLEMENTING)).isFalse();
        assertThat(workflow.canFrom(EmergencyChangeWorkflow.Action.SV_ACK, ChangeStatus.MONITORING)).isFalse();
    }
}
