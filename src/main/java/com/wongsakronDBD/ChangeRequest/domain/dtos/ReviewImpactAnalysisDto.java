package com.wongsakronDBD.ChangeRequest.domain.dtos;

import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * คำขอลงนามทบทวนผลการวิเคราะห์ผลกระทบโดย Change Manager (หน้า 2 ส่วน ข.)
 * Change Manager เลือก "ประเภทการเปลี่ยนแปลง" (Major/Minor/Emergency) พร้อมลงนามในคราวเดียวกัน
 */
@Getter
@Setter
public class ReviewImpactAnalysisDto {

    @Size(max = 2000, message = "บันทึกการทบทวนยาวเกินไป")
    private String reviewNote;

    /** ประเภทการเปลี่ยนแปลง (บังคับ) — Major/Minor/Emergency; Standard ไม่เข้าขั้นนี้ */
    @NotNull(message = "กรุณาเลือกประเภทการเปลี่ยนแปลง (Major/Minor/Emergency)")
    private ChangeType changeType;
}
