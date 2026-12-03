package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ผลการพิจารณารับคำร้องเบื้องต้น (Initial Approval) — stage ใหม่หลัง SUBMITTED
 * ค่าเริ่มต้นของคำร้องใหม่ = PENDING ; คำร้องเก่าที่ไม่มีค่า (NULL) ให้ถือว่า "ผ่านแล้ว"
 */
public enum InitialDecision {
    PENDING,
    APPROVED,
    REJECTED
}
