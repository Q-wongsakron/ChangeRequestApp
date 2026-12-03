package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ประเภท/วัตถุประสงค์ของไฟล์แนบ เพื่อแยกส่วนการแสดงผลเป็นกลุ่มตามขั้นตอนของคำร้อง
 */
public enum AttachmentCategory {
    GENERAL,            // เอกสารแนบทั่วไป
    IMPACT_ANALYSIS,    // เอกสารประกอบการวิเคราะห์ผลกระทบ (ภาวะเสี่ยง/มาตรการ)
    CHANGE_PLAN,        // เอกสารแนบแผนการดำเนินการ (Change Plan)
    ROLLBACK_PLAN,      // เอกสารแนบแผนการกู้คืน
    EXECUTION_RESULT,   // เอกสารแนบผลการดำเนินงาน (หลักฐาน)
    TEST_RESULT,        // เอกสารแนบผลการทดสอบระบบ
    MONITORING,         // เอกสารผลการเฝ้าระวังหลังดำเนินการ

    // ===== ต่อท้ายเท่านั้น (enum เก็บเป็น STRING) =====
    MEETING_MINUTES,    // รายงานการประชุม CAB (เฉพาะ Major)
    APPROVAL_LETTER     // หนังสืออนุมัติลายลักษณ์อักษร (เฉพาะ Emergency ที่อนุมัติย้อนหลัง)
}
