package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/** สถานะของแบบบันทึก ISMS-3FM-012 (Standard Change) — ผู้ร้องขอเป็นผู้กรอกเอง (ไม่มีขั้น claim) */
public enum StandardRecordStatus {
    IN_PROGRESS,    // กำลังกรอกแบบบันทึก
    AWAITING_ACK,   // ส่งให้ System Owner รับทราบแล้ว
    ACKNOWLEDGED    // รับทราบแล้ว (lock)
}
