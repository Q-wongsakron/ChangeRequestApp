package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportOptions;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;

/**
 * สร้างไฟล์รายงาน (PDF/Excel) จากหน้า "รายงานย้อนหลัง" ตามตัวกรองปัจจุบัน
 */
public interface AuditReportService {

    ExportFile buildPdf(AuditFilterDto filter, User currentUser, AuditExportOptions options);

    ExportFile buildExcel(AuditFilterDto filter, User currentUser, AuditExportOptions options);

    /** ค่า default (ใช้ config) */
    default ExportFile buildPdf(AuditFilterDto filter, User currentUser) {
        return buildPdf(filter, currentUser, new AuditExportOptions());
    }

    default ExportFile buildExcel(AuditFilterDto filter, User currentUser) {
        return buildExcel(filter, currentUser, new AuditExportOptions());
    }

    /** ไฟล์ผลลัพธ์ + ชื่อไฟล์ที่แนะนำ */
    record ExportFile(byte[] content, String fileName) {
    }
}
