package com.wongsakronDBD.ChangeRequest.services.Impl.notification;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * ตารางกฎการแจ้งเตือนตามสถานะ (status → role → requiresAction → message template)
 *
 * ออกแบบตาม ISMS-2PR-003 (ปรับ mapping ให้ตรงกับ workflow จริงของระบบนี้):
 *  - ส่งเฉพาะ role ที่เป็น "เจ้าของงาน" ของสถานะนั้น ไม่ broadcast ทุก role
 *  - requiresAction=false = เป็นสถานะที่ role นั้นไม่ต้องลงมือ (แค่รอ/เป็นสถานะภายใน) → ไม่ส่ง
 *  - resolve ผู้รับ "รายคำร้อง" เสมอ (ดู NotificationRecipientResolver) ไม่ query role แบบ global
 *  - ข้อความบอก "ต้องทำอะไร" + มี placeholder {code} = เลขที่คำร้อง
 */
public final class NotificationRule {

    private NotificationRule() {
    }

    public enum RecipientRole {
        REQUESTER,        // ผู้ร้องขอของคำร้องนี้
        ASSIGNEE,         // ผู้รับผิดชอบ (assignees) ของคำร้องนี้
        CAB,              // สมาชิก CAB ที่ถูกกำหนดให้คำร้องนี้ (ไประบุตัวจากรายชื่อประชุม)
        SYSTEM_OWNER,     // System Owner ของ (ระบบ + สาย) ที่ผูกกับคำร้อง
        SERVICE_OWNER,    // Service Owner ของระบบที่ผูกกับคำร้อง
        CHANGE_MANAGER,   // Change Manager (role ส่วนกลาง)
        APPROVER,         // ผู้อนุมัติตามระดับ: CAB ถ้า requiresCabApproval ไม่งั้น Service Owner
        REQUEST_APPROVER  // "ผู้อนุมัติคำร้อง" ของระบบที่ผูกกับคำร้อง (fallback = System Owner เดิม)
    }

    public record Rule(RecipientRole role, boolean requiresAction, String messageTemplate) {
    }

    private static final Map<ChangeStatus, List<Rule>> MAP = new EnumMap<>(ChangeStatus.class);

    private static Rule a(RecipientRole role, String msg) {
        return new Rule(role, true, msg);
    }

    /** ใช้เมื่อต้องการระบุว่า role นั้นไม่ต้องลงมือ (requiresAction=false) — สถานะนั้นจะไม่ถูกส่ง */
    @SuppressWarnings("unused")
    private static Rule passive(RecipientRole role, String msg) {
        return new Rule(role, false, msg);
    }

    static {
        // ---- Minor / กลาง ----
        // ผู้พิจารณารับคำร้อง = "ผู้อนุมัติคำร้อง" ของระบบ (ที่ admin กำหนด) — ไม่ใช่ System Owner แล้ว
        // (ถ้าระบบยังไม่ตั้งผู้อนุมัติ ตัว resolver จะ fallback ไปที่ System Owner เดิม)
        MAP.put(ChangeStatus.SUBMITTED, List.of(
                a(RecipientRole.REQUEST_APPROVER, "คำร้อง {code} ส่งเข้ามาใหม่ — โปรดพิจารณารับคำร้อง")));
        MAP.put(ChangeStatus.SCREENING, List.of(
                a(RecipientRole.SYSTEM_OWNER, "คำร้อง {code} รอคุณวิเคราะห์ผลกระทบและมอบหมายผู้รับผิดชอบ")));
        MAP.put(ChangeStatus.PENDING_REVIEW, List.of(
                a(RecipientRole.CHANGE_MANAGER, "คำร้อง {code} รอคุณทบทวนผลการวิเคราะห์")));
        MAP.put(ChangeStatus.PENDING_APPROVAL, List.of(
                a(RecipientRole.APPROVER, "คำร้อง {code} รอการอนุมัติจากคุณ")));
        MAP.put(ChangeStatus.APPROVED, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} ได้รับอนุมัติแล้ว — โปรดเริ่มดำเนินการ")));
        // สถานะ "ผลลัพธ์/แจ้งทราบ" (ไม่มีงานต้องทำต่อ) → requiresAction=false (ไม่เด้งเตือน)
        MAP.put(ChangeStatus.REJECTED, List.of(
                passive(RecipientRole.REQUESTER, "คำร้อง {code} ไม่ผ่านการอนุมัติ")));
        MAP.put(ChangeStatus.MONITORING, List.of(
                passive(RecipientRole.SERVICE_OWNER, "คำร้อง {code} — เฝ้าระวังผลกระทบหลังดำเนินการ")));
        MAP.put(ChangeStatus.CLOSED_SUCCESS, List.of(
                passive(RecipientRole.REQUESTER, "คำร้อง {code} ปิดสำเร็จแล้ว")));
        MAP.put(ChangeStatus.CLOSED_FAILED, List.of(
                passive(RecipientRole.REQUESTER, "คำร้อง {code} ยุติโดยไม่สำเร็จ")));
        MAP.put(ChangeStatus.CANCELLED, List.of(
                passive(RecipientRole.REQUESTER, "คำร้อง {code} ถูกยกเลิก")));

        // ---- Standard / Minor operating ----
        MAP.put(ChangeStatus.IN_PROGRESS, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} อยู่ระหว่างดำเนินการ — โปรดบันทึกผลการดำเนินงาน"),
                a(RecipientRole.REQUESTER, "คำร้อง {code} อยู่ระหว่างดำเนินการ — โปรดกรอก/ตรวจสอบแบบบันทึก")));

        // ---- Major (CAB) ----
        MAP.put(ChangeStatus.CAB_MEETING_SCHEDULED, List.of(
                a(RecipientRole.CAB, "คำร้อง {code} — มีการนัดประชุม CAB โปรดเตรียมข้อมูลและเข้าร่วมประชุม")));
        MAP.put(ChangeStatus.CAB_ANALYZING, List.of(
                a(RecipientRole.CAB, "คำร้อง {code} — อยู่ระหว่างวิเคราะห์ผลกระทบ (CAB)")));
        MAP.put(ChangeStatus.PLAN_PREPARATION, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} — โปรดจัดทำ/ปรับแผนการดำเนินงานและแผนกู้คืน")));
        MAP.put(ChangeStatus.CAB_REVIEW, List.of(
                a(RecipientRole.CAB, "คำร้อง {code} รอ CAB พิจารณาแผนการดำเนินงาน")));
        MAP.put(ChangeStatus.ROLLED_BACK, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} — กู้คืนระบบแล้ว โปรดปรับแผนใหม่")));
        MAP.put(ChangeStatus.IMPLEMENTING, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} — โปรดดำเนินการเปลี่ยนแปลงตามแผน")));
        MAP.put(ChangeStatus.AWAITING_CAB_ACK, List.of(
                a(RecipientRole.CAB, "คำร้อง {code} รอ CAB ลงนามรับทราบผลการเปลี่ยนแปลง"),
                a(RecipientRole.SYSTEM_OWNER, "คำร้อง {code} รอลงนามรับทราบผลการเปลี่ยนแปลง")));

        // ---- Emergency ----
        MAP.put(ChangeStatus.EMERGENCY_ASSIGNED, List.of(
                a(RecipientRole.ASSIGNEE, "คำร้อง {code} (Emergency) — โปรดดำเนินการตามขั้นตอนเร่งด่วน")));
        MAP.put(ChangeStatus.AWAITING_ACK, List.of(
                a(RecipientRole.SERVICE_OWNER, "คำร้อง {code} รอ Service Owner ลงนามรับทราบผล"),
                a(RecipientRole.SYSTEM_OWNER, "คำร้อง {code} รอลงนามรับทราบผลการเปลี่ยนแปลง")));
    }

    public static List<Rule> rulesFor(ChangeStatus status) {
        if (status == null) {
            return List.of();
        }
        return MAP.getOrDefault(status, List.of());
    }

    /** แทน {code} ด้วยเลขที่คำร้อง (ถ้าไม่มีใช้ "ฉบับร่าง") */
    public static String render(String template, ChangeRequest cr) {
        String code = (cr != null && cr.getChangeCode() != null && !cr.getChangeCode().isBlank())
                ? cr.getChangeCode() : "ฉบับร่าง";
        return template == null ? "" : template.replace("{code}", code);
    }
}
