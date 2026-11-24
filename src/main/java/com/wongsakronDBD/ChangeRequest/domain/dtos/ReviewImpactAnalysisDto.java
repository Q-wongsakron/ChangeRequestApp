package com.wongsakronDBD.ChangeRequest.domain.dtos;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * คำขอลงนามทบทวนผลการวิเคราะห์ผลกระทบโดย Change Manager (หน้า 2 ส่วน ข.)
 */
@Getter
@Setter
public class ReviewImpactAnalysisDto {

    @Size(max = 2000, message = "บันทึกการทบทวนยาวเกินไป")
    private String reviewNote;
}
