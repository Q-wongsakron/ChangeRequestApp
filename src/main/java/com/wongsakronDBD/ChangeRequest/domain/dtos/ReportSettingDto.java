package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

/** ชื่อ/ตำแหน่งผู้ลงนามในรายงานรายเดือน (ผอ.ทส.) — ตั้งค่าได้โดย Admin */
@Getter
@Setter
public class ReportSettingDto {
    private String signer1Name;
    private String signer1Position;
    private String signer2Name;
    private String signer2Position;
}
