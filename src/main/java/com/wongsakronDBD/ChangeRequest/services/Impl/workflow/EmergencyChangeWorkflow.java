package com.wongsakronDBD.ChangeRequest.services.Impl.workflow;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Workflow ของการเปลี่ยนแปลงระดับ Emergency (ISMS 2569-V1.0) — แหล่งความจริงเดียว
 * ของตาราง transition + สิทธิ์รายบทบาท
 *
 * ใช้เฉพาะ changeType = EMERGENCY เท่านั้น; ไม่ยุ่งกับ Minor/Standard/Major
 * จุดแยกเส้นทางมีจุดเดียวที่ ChangeRequestServiceImpl.classify()
 */
@Component
public class EmergencyChangeWorkflow {

    public enum Action {
        DECLARE,            // จัดประเภท Emergency + กำหนด Assignee (CM/SO)
        START_PLAN,         // เลือกเส้นทางทำแผนก่อน (Assignee)
        START_IMPLEMENT,    // เลือกเส้นทางลัด: ลงมือก่อน (Assignee)
        SAVE_PLAN,          // บันทึกผลกระทบ/แผน (Assignee)
        BEGIN_IMPLEMENT,    // เริ่มดำเนินการจากขั้นทำแผน (Assignee)
        RECORD_RESULT,      // บันทึกผลดำเนินการ (+กู้คืน) (Assignee)
        REVISE_PLAN,        // กู้คืนแล้ววนกลับไปกำหนดแผนใหม่ (Assignee)
        CLOSE_MONITORING,   // ปิดหลังเฝ้าระวัง -> AWAITING_ACK (Assignee)
        SV_ACK,             // Service Owner ลงนามรับทราบ -> CLOSED_SUCCESS
        CANCEL              // ยกเลิกก่อน IMPLEMENTING (ผู้ร้องขอ + เหตุผล)
    }

    public record Transition(Action action, ChangeStatus from, ChangeStatus to, Set<Role> roles) {
    }

    private static final Set<Role> CM_SO = EnumSet.of(Role.CHANGE_MANAGER, Role.SYSTEM_OWNER);
    private static final Set<Role> ASG = EnumSet.of(Role.ASSIGNEE);
    private static final Set<Role> SV = EnumSet.of(Role.SERVICE_OWNER);
    private static final Set<Role> REQ = EnumSet.of(Role.REQUESTER);

    private static final List<Transition> TABLE = List.of(
            new Transition(Action.DECLARE, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.EMERGENCY_ASSIGNED, CM_SO),
            new Transition(Action.START_PLAN, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.PLAN_PREPARATION, ASG),
            new Transition(Action.START_IMPLEMENT, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.IMPLEMENTING, ASG),
            new Transition(Action.SAVE_PLAN, ChangeStatus.PLAN_PREPARATION, ChangeStatus.PLAN_PREPARATION, ASG),
            new Transition(Action.SAVE_PLAN, ChangeStatus.IMPLEMENTING, ChangeStatus.IMPLEMENTING, ASG),
            new Transition(Action.SAVE_PLAN, ChangeStatus.MONITORING, ChangeStatus.MONITORING, ASG),
            new Transition(Action.BEGIN_IMPLEMENT, ChangeStatus.PLAN_PREPARATION, ChangeStatus.IMPLEMENTING, ASG),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.MONITORING, ASG),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.ROLLED_BACK, ASG),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.CLOSED_FAILED, ASG),
            new Transition(Action.REVISE_PLAN, ChangeStatus.ROLLED_BACK, ChangeStatus.PLAN_PREPARATION, ASG),
            new Transition(Action.CLOSE_MONITORING, ChangeStatus.MONITORING, ChangeStatus.AWAITING_ACK, ASG),
            new Transition(Action.SV_ACK, ChangeStatus.AWAITING_ACK, ChangeStatus.CLOSED_SUCCESS, SV),
            new Transition(Action.CANCEL, ChangeStatus.DRAFT, ChangeStatus.CANCELLED, REQ),
            new Transition(Action.CANCEL, ChangeStatus.SUBMITTED, ChangeStatus.CANCELLED, REQ),
            // ยกเลิกได้ก่อนเริ่มดำเนินการจริง (หลังประกาศ Emergency/ระหว่างทำแผน)
            new Transition(Action.CANCEL, ChangeStatus.EMERGENCY_ASSIGNED, ChangeStatus.CANCELLED, REQ),
            new Transition(Action.CANCEL, ChangeStatus.PLAN_PREPARATION, ChangeStatus.CANCELLED, REQ)
    );

    private static final Map<Action, Set<Role>> ROLES_CACHE = new java.util.EnumMap<>(Action.class);
    static {
        for (Transition t : TABLE) {
            ROLES_CACHE.putIfAbsent(t.action(), t.roles());
        }
    }

    public boolean applies(ChangeRequest cr) {
        return cr != null && cr.getChangeType() == ChangeType.EMERGENCY;
    }

    public boolean isEmergencyStatus(ChangeStatus s) {
        return s == ChangeStatus.EMERGENCY_ASSIGNED || s == ChangeStatus.PLAN_PREPARATION
                || s == ChangeStatus.IMPLEMENTING || s == ChangeStatus.ROLLED_BACK
                || s == ChangeStatus.MONITORING || s == ChangeStatus.AWAITING_ACK;
    }

    public Set<Role> rolesFor(Action action) {
        return ROLES_CACHE.getOrDefault(action, Set.of());
    }

    public boolean roleAllowed(Action action, User user) {
        if (user == null || user.getRoles() == null) {
            return false;
        }
        // ADMIN ทำได้ทุกขั้น (superuser)
        if (user.getRoles().stream().anyMatch(ur -> ur.getRole() == Role.ADMIN)) {
            return true;
        }
        Set<Role> roles = rolesFor(action);
        return user.getRoles().stream().anyMatch(ur -> roles.contains(ur.getRole()));
    }

    public boolean canFrom(Action action, ChangeStatus from) {
        return TABLE.stream().anyMatch(t -> t.action() == action && t.from() == from);
    }

    public boolean canTransition(Action action, ChangeStatus from, ChangeStatus to) {
        return TABLE.stream().anyMatch(t -> t.action() == action && t.from() == from && t.to() == to);
    }

    public List<ChangeStatus> targets(Action action, ChangeStatus from) {
        List<ChangeStatus> out = new ArrayList<>();
        for (Transition t : TABLE) {
            if (t.action() == action && t.from() == from) {
                out.add(t.to());
            }
        }
        return out;
    }

    public Optional<ChangeStatus> singleTarget(Action action, ChangeStatus from) {
        List<ChangeStatus> t = targets(action, from);
        return t.size() == 1 ? Optional.of(t.get(0)) : Optional.empty();
    }

    /** สถานะตั้งต้นของ Emergency เมื่อ classify */
    public ChangeStatus initialStatus() {
        return ChangeStatus.EMERGENCY_ASSIGNED;
    }
}
