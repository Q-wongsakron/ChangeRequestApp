package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

public enum ChangeStatus {
    DRAFT,              // สร้างร่าง
    SUBMITTED,          // ยืนยันส่งแล้ว
    SCREENING,          // System Owner กำลังจัดประเภท/วิเคราะห์ผลกระทบ
    PENDING_REVIEW,     // System Owner ส่งผลวิเคราะห์แล้ว รอ Change Manager ลงนามทบทวน
    PENDING_APPROVAL,   // ผ่านการทบทวนแล้ว รอ Service Owner ตัดสินใจ
    APPROVED,           // อนุมัติแล้ว พร้อมเริ่มดำเนินการ
    REJECTED,           // ไม่อนุมัติ
    IN_PROGRESS,        // กำลังดำเนินการ / กู้คืนแล้วกำลังลองใหม่
    EXECUTION_FAILED,   // ดำเนินการไม่สำเร็จ ยังไม่ได้กู้คืน รอการตัดสินใจ
    MONITORING,         // เฝ้าระวังผลกระทบ ≥3 วันทำการ
    CLOSED_SUCCESS,     // ปิดคำร้อง: สำเร็จ ไม่พบผลกระทบ
    CLOSED_FAILED,      // ปิดคำร้อง: ยุติโดยไม่สำเร็จ (ตัดสินใจเลิกทำต่อ)
    CANCELLED,          // ผู้ร้องขอยกเลิกก่อนเริ่มดำเนินการ

    // ===== สถานะเฉพาะ Major Change (ISMS-3FM-011) — ใช้เฉพาะ changeType = MAJOR =====
    // (ต่อท้ายเท่านั้น; enum เก็บเป็น STRING จึงไม่กระทบข้อมูลเดิม)
    CAB_MEETING_SCHEDULED, // 1) System Owner เสนอ + Change Manager เชิญ/กำหนดประชุม CAB
    CAB_ANALYZING,         // 2) ประชุม CAB วิเคราะห์ผลกระทบ + กำหนดผู้รับผิดชอบ
    PLAN_PREPARATION,      // 3-4) บันทึกการประชุม/มติ + จัดทำ Change Plan และ Roll Back Plan (วนกลับได้)
    CAB_REVIEW,            // 5) CAB พิจารณาแผน (อนุมัติ/ไม่อนุมัติ)
    IMPLEMENTING,          // 6) อนุมัติแล้ว กำลังสำรองข้อมูลและดำเนินการเปลี่ยนแปลง
    ROLLED_BACK,           // 7) ดำเนินการไม่สำเร็จและกู้คืนระบบแล้ว (รอปรับแผน)
    AWAITING_CAB_ACK,      // 8-9) เฝ้าระวังเสร็จ รอ CAB ลงนามรับทราบผลก่อนปิดสำเร็จ

    // ===== สถานะเฉพาะ Emergency Change (ISMS 2569-V1.0) — ใช้เฉพาะ changeType = EMERGENCY =====
    // (ต่อท้ายเท่านั้น; enum เก็บเป็น STRING จึงไม่กระทบข้อมูลเดิม)
    EMERGENCY_ASSIGNED,    // จัดประเภท Emergency + กำหนด Assignee แล้ว
    AWAITING_ACK           // เฝ้าระวังเสร็จ รอ Service Owner ลงนามรับทราบผลก่อนปิดสำเร็จ
}
