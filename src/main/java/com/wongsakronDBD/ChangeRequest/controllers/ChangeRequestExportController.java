package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Export คำร้องเป็นไฟล์ PDF ตามแบบฟอร์ม ISMS-3FM-011
 * GET /api/change-requests/{id}/export/pdf
 */
@RestController
@RequestMapping("/api/change-requests")
public class ChangeRequestExportController {

    private final ChangeRequestExportService exportService;
    private final UserRepository userRepository;

    public ChangeRequestExportController(ChangeRequestExportService exportService,
                                         UserRepository userRepository) {
        this.exportService = exportService;
        this.userRepository = userRepository;
    }

    @GetMapping("/{id}/export/pdf")
    public ResponseEntity<byte[]> exportPdf(@PathVariable UUID id,
                                            @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));

        ChangeRequestExportService.ExportResult result = exportService.exportPdf(id, currentUser);

        // encode ชื่อไฟล์ตาม RFC 5987 (รองรับอักขระไทย/UTF-8)
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.fileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(result.content());
    }

    /** Export แบบฟอร์ม ISMS-3FM-012 (Standard Change + Roll-back Form) */
    @GetMapping("/{id}/export/standard-pdf")
    public ResponseEntity<byte[]> exportStandardPdf(@PathVariable UUID id,
                                                    @AuthenticationPrincipal UserDetails userDetails) {
        User currentUser = userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้งาน"));

        ChangeRequestExportService.ExportResult result = exportService.exportStandardPdf(id, currentUser);

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.fileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(result.content());
    }
}
