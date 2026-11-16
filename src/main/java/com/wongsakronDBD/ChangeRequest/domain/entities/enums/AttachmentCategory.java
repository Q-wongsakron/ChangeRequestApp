package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ประเภท/วัตถุประสงค์ของไฟล์แนบ เพื่อแยกส่วนการแสดงผลเป็นกลุ่มตามขั้นตอนของคำร้อง
 */
public enum AttachmentCategory {
    GENERAL,            // เอกสารแนบทั่วไป
    IMPACT_ANALYSIS,    // เอกสารประกอบการวิเคราะห์ผลกระทบ (แผนดำเนินงาน/แผนสำรองข้อมูล)
    ROLLBACK_PLAN,      // เอกสารแนบแผนการกู้คืน
    EXECUTION_RESULT,   // เอกสารแนบผลการดำเนินงาน (ผลทดสอบ/หลักฐาน)
    MONITORING          // เอกสารผลการเฝ้าระวังหลังดำเนินการ
}
