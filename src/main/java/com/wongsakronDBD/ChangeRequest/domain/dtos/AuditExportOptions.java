package com.wongsakronDBD.ChangeRequest.domain.dtos;

import lombok.Getter;
import lombok.Setter;

/**
 * ตัวเลือกการสร้างรายงาน (override ค่า default จาก config) — null = ใช้ค่า config
 */
@Getter
@Setter
public class AuditExportOptions {
    private Boolean includeToc;
    private Boolean includeWatermark;
    private Boolean includeRequesters;
    private Boolean includeAssignees;
    private Boolean includeHeatmap;
    private Boolean includePrevCompare;
    private Boolean includeLogo;
    private Boolean includeQr;
}
