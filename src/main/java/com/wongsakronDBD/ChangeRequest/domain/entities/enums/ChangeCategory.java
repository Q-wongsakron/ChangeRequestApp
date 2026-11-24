package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ประเภทการเปลี่ยนแปลงที่ผู้ร้องขอเลือกตั้งแต่เปิดคำร้อง (Hardware / Application)
 * ใช้กำหนดเส้นทางงานของ System Owner — คนละความหมายกับ
 * ChangeType (severity: MAJOR/MINOR/...) — ค่า HARDWARE/APPLICATION ตรงกับ SystemCategory
 */
public enum ChangeCategory {
    HARDWARE,
    APPLICATION
}
