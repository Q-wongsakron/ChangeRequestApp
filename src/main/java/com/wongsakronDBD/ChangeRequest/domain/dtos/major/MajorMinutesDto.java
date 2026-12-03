package com.wongsakronDBD.ChangeRequest.domain.dtos.major;

import lombok.Getter;
import lombok.Setter;

/** ขั้น 3: บันทึกการประชุม/มติที่ประชุม (เฉพาะ Major) */
@Getter
@Setter
public class MajorMinutesDto {
    private String minutes;     // รายงานการประชุม
    private String resolution;  // มติที่ประชุม
}
