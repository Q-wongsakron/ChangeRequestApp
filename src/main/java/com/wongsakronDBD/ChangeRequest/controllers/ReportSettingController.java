package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.ReportSettingDto;
import com.wongsakronDBD.ChangeRequest.services.AppSettingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** ตั้งค่ารายงานรายเดือน (ชื่อ/ตำแหน่งผู้ลงนาม) — จัดการโดยผู้ดูแลระบบ */
@RestController
@RequestMapping("/admin/report-settings")
public class ReportSettingController {

    private final AppSettingService appSettingService;

    public ReportSettingController(AppSettingService appSettingService) {
        this.appSettingService = appSettingService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','CHANGE_MANAGER')")
    public ResponseEntity<Map<String, String>> get() {
        return ResponseEntity.ok(appSettingService.getReportSettingMap());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> update(@RequestBody ReportSettingDto dto) {
        appSettingService.putReportSetting(dto);
        return ResponseEntity.ok(appSettingService.getReportSettingMap());
    }
}
