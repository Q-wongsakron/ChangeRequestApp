package com.wongsakronDBD.ChangeRequest.controllers;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportOptions;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditFilterDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.repositories.UserRepository;
import com.wongsakronDBD.ChangeRequest.services.AuditReportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Export รายงานย้อนหลัง (PDF/Excel) — ใช้ตัวกรองชุดเดียวกับหน้าจอ
 * อนุญาตเฉพาะ 5 บทบาท (ไม่รวม Requester) → เรียกตรงได้ 403
 */
@RestController
@RequestMapping("/change-requests/audit/export")
@PreAuthorize("hasAnyRole('SYSTEM_OWNER','CHANGE_MANAGER','SERVICE_OWNER','ASSIGNEE','ADMIN')")
public class AuditExportController {

    private final AuditReportService auditReportService;
    private final UserRepository userRepository;
    private final com.wongsakronDBD.ChangeRequest.services.MonthlySummaryService monthlySummaryService;
    private final com.wongsakronDBD.ChangeRequest.services.Impl.export.MonthlySummaryDocxRenderer monthlyDocxRenderer;
    private final com.wongsakronDBD.ChangeRequest.services.Impl.export.DocxToPdfConverter docxToPdfConverter;

    public AuditExportController(AuditReportService auditReportService, UserRepository userRepository,
                                 com.wongsakronDBD.ChangeRequest.services.MonthlySummaryService monthlySummaryService,
                                 com.wongsakronDBD.ChangeRequest.services.Impl.export.MonthlySummaryDocxRenderer monthlyDocxRenderer,
                                 com.wongsakronDBD.ChangeRequest.services.Impl.export.DocxToPdfConverter docxToPdfConverter) {
        this.auditReportService = auditReportService;
        this.userRepository = userRepository;
        this.monthlySummaryService = monthlySummaryService;
        this.monthlyDocxRenderer = monthlyDocxRenderer;
        this.docxToPdfConverter = docxToPdfConverter;
    }

    /** รายงานรายเดือน "ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน" — สิทธิ์เดียวกับหน้ารายงานย้อนหลัง */
    @GetMapping("/monthly")
    public ResponseEntity<byte[]> monthly(@RequestParam int year,
                                          @RequestParam int month,
                                          @RequestParam(defaultValue = "docx") String format,
                                          @AuthenticationPrincipal UserDetails userDetails) {
        currentUser(userDetails);
        com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto d = monthlySummaryService.build(year, month);
        byte[] docx = monthlyDocxRenderer.render(d);
        String base = "สรุปการเปลี่ยนแปลง_" + d.getMonthNameTh() + "_" + d.getBeYear();
        if ("pdf".equalsIgnoreCase(format)) {
            byte[] pdf = docxToPdfConverter.convert(docx, base);
            return download(new AuditReportService.ExportFile(pdf, base + ".pdf"), MediaType.APPLICATION_PDF);
        }
        return download(new AuditReportService.ExportFile(docx, base + ".docx"),
                MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
    }

    private User currentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("ไม่พบผู้ใช้"));
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@ModelAttribute AuditFilterDto filter,
                                      @RequestParam(required = false) Boolean includeToc,
                                      @RequestParam(required = false) Boolean includeWatermark,
                                      @RequestParam(required = false) Boolean includeRequesters,
                                      @RequestParam(required = false) Boolean includeAssignees,
                                      @RequestParam(required = false) Boolean includeHeatmap,
                                      @RequestParam(required = false) Boolean includePrevCompare,
                                      @RequestParam(required = false) Boolean includeLogo,
                                      @RequestParam(required = false) Boolean includeQr,
                                      @AuthenticationPrincipal UserDetails userDetails) {
        AuditExportOptions opts = options(includeToc, includeWatermark, includeRequesters, includeAssignees,
                includeHeatmap, includePrevCompare, includeLogo, includeQr);
        AuditReportService.ExportFile file = auditReportService.buildPdf(filter, currentUser(userDetails), opts);
        return download(file, MediaType.APPLICATION_PDF);
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(@ModelAttribute AuditFilterDto filter,
                                        @RequestParam(required = false) Boolean includeToc,
                                        @RequestParam(required = false) Boolean includeWatermark,
                                        @RequestParam(required = false) Boolean includeRequesters,
                                        @RequestParam(required = false) Boolean includeAssignees,
                                        @RequestParam(required = false) Boolean includeHeatmap,
                                        @RequestParam(required = false) Boolean includePrevCompare,
                                        @RequestParam(required = false) Boolean includeLogo,
                                        @RequestParam(required = false) Boolean includeQr,
                                        @AuthenticationPrincipal UserDetails userDetails) {
        AuditExportOptions opts = options(includeToc, includeWatermark, includeRequesters, includeAssignees,
                includeHeatmap, includePrevCompare, includeLogo, includeQr);
        AuditReportService.ExportFile file = auditReportService.buildExcel(filter, currentUser(userDetails), opts);
        return download(file, MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    private AuditExportOptions options(Boolean toc, Boolean wm, Boolean req, Boolean asg, Boolean hm, Boolean pc, Boolean logo, Boolean qr) {
        AuditExportOptions o = new AuditExportOptions();
        o.setIncludeToc(toc);
        o.setIncludeWatermark(wm);
        o.setIncludeRequesters(req);
        o.setIncludeAssignees(asg);
        o.setIncludeHeatmap(hm);
        o.setIncludePrevCompare(pc);
        o.setIncludeLogo(logo);
        o.setIncludeQr(qr);
        return o;
    }

    private ResponseEntity<byte[]> download(AuditReportService.ExportFile file, MediaType type) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(type)
                .body(file.content());
    }
}
