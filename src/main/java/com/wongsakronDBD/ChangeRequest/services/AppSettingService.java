package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ReportSettingDto;

import java.util.Map;

public interface AppSettingService {

    /** ชื่อ/ตำแหน่งผู้ลงนามในรายงาน (พร้อมค่าเริ่มต้น) */
    ReportSettingDto getReportSetting();

    /** ค่าตั้งรายงานในรูป map สำหรับส่งให้ UI */
    Map<String, String> getReportSettingMap();

    /** บันทึกชื่อ/ตำแหน่งผู้ลงนาม */
    void putReportSetting(ReportSettingDto dto);
}
