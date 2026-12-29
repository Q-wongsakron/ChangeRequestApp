package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

/**
 * ตัวเลือกตอน "ลงนามรับทราบ" (ขั้นตอนสุดท้าย) — ระบุว่ามีเอกสาร/หลักฐานที่แนบหรือไม่
 * ดีฟอลต์ = ไม่มี (false). ถ้าเลือก true ต้องมีไฟล์แนบจริงในหมวดนั้น
 */
@Getter
@Setter
public class AcknowledgeDto {

    /** มีเอกสาร/หลักฐาน "ผลการดำเนินงาน" (หมวด EXECUTION_RESULT) แนบ */
    private Boolean hasExecutionResult = false;

    /** มีเอกสาร/หลักฐาน "ผลการทดสอบระบบ" (หมวด TEST_RESULT) แนบ */
    private Boolean hasTestResult = false;
}
