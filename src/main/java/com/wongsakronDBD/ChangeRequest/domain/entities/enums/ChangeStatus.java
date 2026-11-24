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
    CANCELLED           // ผู้ร้องขอยกเลิกก่อนเริ่มดำเนินการ
}
