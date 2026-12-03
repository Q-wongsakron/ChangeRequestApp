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
 * Workflow ของการเปลี่ยนแปลงระดับ Major (ISMS-3FM-011) — แหล่งความจริงเดียว
 * ของ "ตาราง transition ที่อนุญาต" และ "สิทธิ์รายบทบาท"
 *
 * โครงสร้าง/ผลลัพธ์เหมือน Minor (REJECTED / CLOSED_FAILED / CLOSED_SUCCESS / CANCELLED)
 * ต่างเฉพาะที่มีขั้น CAB (นัดประชุม วิเคราะห์ อนุมัติ รับทราบ) + role CAB
 *
 * ใช้เฉพาะ changeType = MAJOR เท่านั้น; ไม่ยุ่งกับ Minor/Standard/Emergency
 * จุดแยกเส้นทางมีจุดเดียวที่ ChangeRequestServiceImpl.classify()
 */
@Component
public class MajorChangeWorkflow {

    /** กิจกรรมของ Major */
    public enum Action {
        SCHEDULE_MEETING,   // นัดประชุม CAB + กรอกช่องประชุม (CM/SO)
        RECORD_ANALYSIS,    // กรอกผลวิเคราะห์ผลกระทบ + กำหนด Assignee (CM/SO)
        RECORD_MINUTES,     // บันทึกการประชุม/มติ (CM/SO)
        SAVE_PLAN,          // จัดทำ Change Plan + Roll Back Plan ต่อรอบ (CM/SO)
        SUBMIT_REVIEW,      // ยืนยันส่งให้ CAB พิจารณา (CM เท่านั้น)
        CAB_DECISION,       // CAB ลงมติ อนุมัติ/ไม่อนุมัติ/ยุติ (CAB)
        RECORD_RESULT,      // บันทึกผลดำเนินการ (+กู้คืน) (Assignee ที่ถูกมอบหมาย)
        REVISE_PLAN,        // วนกลับไปปรับแผน (CM)
        CLOSE_MONITORING,   // ปิดงานหลังเฝ้าระวัง (Assignee ที่ถูกมอบหมาย)
        CAB_ACK,            // CAB ลงนามรับทราบผล → ปิดสำเร็จ (CAB)
        CANCEL              // ยกเลิกก่อนเข้า IMPLEMENTING (CM หรือผู้ร้องขอ ต้องมีเหตุผล)
    }

    /** หนึ่งแถวของตาราง: action เดินจาก from ไป to ได้หรือไม่ พร้อมบทบาทที่อนุญาต */
    public record Transition(Action action, ChangeStatus from, ChangeStatus to, Set<Role> roles) {
    }

    private static final Set<Role> CM = EnumSet.of(Role.CHANGE_MANAGER);
    private static final Set<Role> CM_SO = EnumSet.of(Role.CHANGE_MANAGER, Role.SYSTEM_OWNER);
    private static final Set<Role> CAB = EnumSet.of(Role.CAB);
    private static final Set<Role> ASG = EnumSet.of(Role.ASSIGNEE);
    private static final Set<Role> CM_REQ = EnumSet.of(Role.CHANGE_MANAGER, Role.REQUESTER);

    private static final List<Transition> TABLE = List.of(
            new Transition(Action.SCHEDULE_MEETING, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_MEETING_SCHEDULED, CM_SO),
            new Transition(Action.RECORD_ANALYSIS, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CAB_ANALYZING, CM_SO),
            new Transition(Action.RECORD_MINUTES, ChangeStatus.CAB_ANALYZING, ChangeStatus.PLAN_PREPARATION, CM_SO),
            new Transition(Action.SAVE_PLAN, ChangeStatus.PLAN_PREPARATION, ChangeStatus.PLAN_PREPARATION, CM_SO),
            new Transition(Action.SUBMIT_REVIEW, ChangeStatus.PLAN_PREPARATION, ChangeStatus.CAB_REVIEW, CM),
            new Transition(Action.CAB_DECISION, ChangeStatus.CAB_REVIEW, ChangeStatus.IMPLEMENTING, CAB),
            new Transition(Action.CAB_DECISION, ChangeStatus.CAB_REVIEW, ChangeStatus.PLAN_PREPARATION, CAB),
            new Transition(Action.CAB_DECISION, ChangeStatus.CAB_REVIEW, ChangeStatus.REJECTED, CAB),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.MONITORING, ASG),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.ROLLED_BACK, ASG),
            new Transition(Action.RECORD_RESULT, ChangeStatus.IMPLEMENTING, ChangeStatus.CLOSED_FAILED, ASG),
            new Transition(Action.REVISE_PLAN, ChangeStatus.ROLLED_BACK, ChangeStatus.PLAN_PREPARATION, CM),
            new Transition(Action.CLOSE_MONITORING, ChangeStatus.MONITORING, ChangeStatus.AWAITING_CAB_ACK, ASG),
            new Transition(Action.CAB_ACK, ChangeStatus.AWAITING_CAB_ACK, ChangeStatus.CLOSED_SUCCESS, CAB),
            new Transition(Action.CANCEL, ChangeStatus.CAB_MEETING_SCHEDULED, ChangeStatus.CANCELLED, CM_REQ),
            new Transition(Action.CANCEL, ChangeStatus.CAB_ANALYZING, ChangeStatus.CANCELLED, CM_REQ),
            new Transition(Action.CANCEL, ChangeStatus.PLAN_PREPARATION, ChangeStatus.CANCELLED, CM_REQ),
            new Transition(Action.CANCEL, ChangeStatus.CAB_REVIEW, ChangeStatus.CANCELLED, CM_REQ)
    );

    private static final Map<Action, Set<Role>> ROLES_CACHE = new java.util.EnumMap<>(Action.class);
    static {
        for (Transition t : TABLE) {
            ROLES_CACHE.putIfAbsent(t.action(), t.roles());
        }
    }

    public boolean applies(ChangeRequest cr) {
        return cr != null && cr.getChangeType() == ChangeType.MAJOR;
    }

    public boolean isMajorStatus(ChangeStatus s) {
        return s == ChangeStatus.CAB_MEETING_SCHEDULED || s == ChangeStatus.CAB_ANALYZING
                || s == ChangeStatus.PLAN_PREPARATION || s == ChangeStatus.CAB_REVIEW
                || s == ChangeStatus.IMPLEMENTING || s == ChangeStatus.ROLLED_BACK
                || s == ChangeStatus.AWAITING_CAB_ACK;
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

    /** สถานะตั้งต้นของ Major เมื่อ classify เป็น MAJOR */
    public ChangeStatus initialStatus() {
        return ChangeStatus.CAB_MEETING_SCHEDULED;
    }
}
