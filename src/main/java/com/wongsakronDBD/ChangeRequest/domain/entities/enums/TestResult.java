package com.wongsakronDBD.ChangeRequest.domain.entities.enums;

/**
 * ผลการทดสอบ (หน้า 3 ส่วน ค.) ตามแบบฟอร์ม ISMS-3FM-011
 * ผ่าน / ไม่ผ่าน / ไม่มีการทดสอบ / ผ่านแบบมีเงื่อนไข
 */
public enum TestResult {
    PASSED,
    FAILED,
    NOT_TESTED,
    PASSED_WITH_CONDITIONS
}
