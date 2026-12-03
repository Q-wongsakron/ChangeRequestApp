package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ขั้นตอนที่คำร้องถูก "ปฏิเสธ" (เพื่อแยกในรายงาน/audit)
 */
public enum RejectedStage {
    INITIAL,    // ปฏิเสธตั้งแต่ขั้นพิจารณารับคำร้องเบื้องต้น
    APPROVAL    // ปฏิเสธตอนขั้นอนุมัติ (Service Owner/CAB)
}
