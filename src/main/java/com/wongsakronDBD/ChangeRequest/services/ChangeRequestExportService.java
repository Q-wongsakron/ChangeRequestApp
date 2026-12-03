package com.wongsakronDBD.ChangeRequest.services;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;

import java.util.UUID;

/**
 * Export คำร้องเป็นเอกสาร PDF ตามแบบฟอร์ม ISMS-3FM-011
 * แยกออกจาก ChangeRequestService เพื่อไม่ให้ service หลักบวม
 */
public interface ChangeRequestExportService {

    /** ผลลัพธ์การ export: เนื้อไฟล์ PDF + ชื่อไฟล์ที่ใช้ใน Content-Disposition */
    record ExportResult(byte[] content, String fileName) {
    }

    /**
     * สร้าง PDF ของคำร้อง (ตรวจสิทธิ์ด้วย canView ภายใน)
     *
     * @throws org.springframework.security.access.AccessDeniedException ถ้าไม่มีสิทธิ์ดูคำร้องนี้
     * @throws RuntimeException ถ้าไม่พบคำร้อง
     */
    ExportResult exportPdf(UUID changeRequestId, User currentUser);

    /**
     * สร้าง PDF แบบฟอร์ม ISMS-3FM-012 (Standard Change + Roll-back Form) สำหรับ CR ประเภท Standard
     *
     * @throws org.springframework.security.access.AccessDeniedException ถ้าไม่มีสิทธิ์ดูคำร้องนี้
     * @throws IllegalStateException ถ้าคำร้องไม่ใช่ประเภท Standard
     */
    ExportResult exportStandardPdf(UUID changeRequestId, User currentUser);
}
