package com.wongsakronDBD.ChangeRequest.services.Impl;

import com.wongsakronDBD.ChangeRequest.domain.entities.Attachments;
import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.RollbackRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.AttachmentCategory;
import com.wongsakronDBD.ChangeRequest.repositories.AttachmentRepository;
import com.wongsakronDBD.ChangeRequest.repositories.ChangeRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.RollbackRequestRepository;
import com.wongsakronDBD.ChangeRequest.repositories.StandardChangeRecordRepository;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestExportService;
import com.wongsakronDBD.ChangeRequest.services.ChangeRequestService;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.AttachmentPdfMerger;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011PdfRenderer;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm012PdfRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ChangeRequestExportServiceImpl implements ChangeRequestExportService {

    private static final Logger log = LoggerFactory.getLogger(ChangeRequestExportServiceImpl.class);

    // ลำดับหมวดเอกสารแนบ (ตายตัว ห้ามสลับ)
    private static final List<AttachmentCategory> CATEGORY_ORDER = List.of(
            AttachmentCategory.GENERAL,
            AttachmentCategory.IMPACT_ANALYSIS,
            AttachmentCategory.CHANGE_PLAN,
            AttachmentCategory.ROLLBACK_PLAN,
            AttachmentCategory.EXECUTION_RESULT,
            AttachmentCategory.TEST_RESULT,
            AttachmentCategory.MONITORING);

    private static final Map<AttachmentCategory, String> CATEGORY_LABELS = Map.of(
            AttachmentCategory.GENERAL, "เอกสารแนบจาก Requester",
            AttachmentCategory.IMPACT_ANALYSIS, "เอกสารประกอบการวิเคราะห์ผลกระทบ",
            AttachmentCategory.CHANGE_PLAN, "เอกสารแนบแผนการดำเนินการ",
            AttachmentCategory.ROLLBACK_PLAN, "เอกสารแนบแผนการกู้คืน (Rollback Plan)",
            AttachmentCategory.EXECUTION_RESULT, "เอกสารแนบผลการดำเนินงาน",
            AttachmentCategory.TEST_RESULT, "เอกสารแนบผลการทดสอบระบบ",
            AttachmentCategory.MONITORING, "เอกสารผลการเฝ้าระวัง (Monitoring)");

    private final ChangeRequestRepository changeRequestRepository;
    private final ChangeRequestService changeRequestService;
    private final Isms3fm011PdfRenderer renderer;
    private final Isms3fm012PdfRenderer standardRenderer;
    private final AttachmentPdfMerger merger;
    private final ChangeRequestExportAuditService auditService;
    private final AttachmentRepository attachmentRepository;
    private final RollbackRequestRepository rollbackRequestRepository;
    private final StandardChangeRecordRepository standardChangeRecordRepository;

    @Value("${app.upload-dir:uploads/}")
    private String uploadDir = "uploads/";

    public ChangeRequestExportServiceImpl(ChangeRequestRepository changeRequestRepository,
                                          ChangeRequestService changeRequestService,
                                          Isms3fm011PdfRenderer renderer,
                                          Isms3fm012PdfRenderer standardRenderer,
                                          AttachmentPdfMerger merger,
                                          ChangeRequestExportAuditService auditService,
                                          AttachmentRepository attachmentRepository,
                                          RollbackRequestRepository rollbackRequestRepository,
                                          StandardChangeRecordRepository standardChangeRecordRepository) {
        this.changeRequestRepository = changeRequestRepository;
        this.changeRequestService = changeRequestService;
        this.renderer = renderer;
        this.standardRenderer = standardRenderer;
        this.merger = merger;
        this.auditService = auditService;
        this.attachmentRepository = attachmentRepository;
        this.rollbackRequestRepository = rollbackRequestRepository;
        this.standardChangeRecordRepository = standardChangeRecordRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ExportResult exportPdf(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        // เปิดเอกสารได้: ผู้ที่มีสิทธิ์ดูคำร้องนี้อยู่แล้ว หรือบทบาทในหน้ารายงานย้อนหลัง (5 บทบาท ไม่รวม Requester)
        if (currentUser == null
                || !(changeRequestService.canView(changeRequestId, currentUser)
                        || changeRequestService.canAccessAudit(currentUser))) {
            throw new AccessDeniedException("ไม่มีสิทธิ์เข้าถึงเอกสารของคำร้องนี้");
        }

        warmUpForRender(cr);

        byte[] mainPdf = renderer.render(cr);

        // รวมไฟล์แนบต่อท้าย (ตามลำดับหมวด) — ห้ามทำให้ฟอร์มหลักล้ม
        byte[] merged = mainPdf;
        try {
            List<AttachmentPdfMerger.Group> groups = buildAttachmentGroups(cr);
            merged = merger.merge(mainPdf, groups, cr.getChangeCode(),
                    cr.getSystem() != null ? cr.getSystem().getName() : null);
        } catch (Exception ex) {
            log.error("รวมไฟล์แนบไม่สำเร็จ (คืนเฉพาะฟอร์มหลัก): {}", ex.getMessage(), ex);
        }

        String fileName = (cr.getChangeCode() != null && !cr.getChangeCode().isBlank()
                ? cr.getChangeCode() : "draft") + ".pdf";

        // audit: ใครดาวน์โหลดเมื่อไหร่ (ไม่เปลี่ยนสถานะ) — เขียนใน transaction แยก
        auditService.recordDownload(cr.getChangeId(), currentUser.getId());

        return new ExportResult(merged, fileName);
    }

    @Override
    @Transactional(readOnly = true)
    public ExportResult exportStandardPdf(UUID changeRequestId, User currentUser) {
        ChangeRequest cr = changeRequestRepository.findById(changeRequestId)
                .orElseThrow(() -> new RuntimeException("ไม่พบคำร้อง"));

        if (!cr.isStandardPreApproved()) {
            throw new IllegalStateException("คำร้องนี้ไม่ใช่ประเภท Standard (Pre-Approved)");
        }
        if (currentUser == null
                || !(changeRequestService.canView(changeRequestId, currentUser)
                        || changeRequestService.canAccessAudit(currentUser))) {
            throw new AccessDeniedException("ไม่มีสิทธิ์เข้าถึงเอกสารของคำร้องนี้");
        }

        warmUpForRender(cr);
        StandardChangeRecord rec = standardChangeRecordRepository
                .findByChangeRequestChangeId(changeRequestId).orElse(null);
        if (rec != null) {
            rec.getOperator();
            rec.getAcknowledgedBy();
        }

        byte[] mainPdf = standardRenderer.render(cr, rec);

        byte[] merged = mainPdf;
        try {
            List<AttachmentPdfMerger.Group> groups = buildAttachmentGroups(cr);
            merged = merger.merge(mainPdf, groups, cr.getChangeCode(),
                    cr.getSystem() != null ? cr.getSystem().getName() : null);
        } catch (Exception ex) {
            log.error("รวมไฟล์แนบไม่สำเร็จ (คืนเฉพาะฟอร์มหลัก): {}", ex.getMessage(), ex);
        }

        String base = (cr.getChangeCode() != null && !cr.getChangeCode().isBlank()
                ? cr.getChangeCode() : "draft");
        auditService.recordDownload(cr.getChangeId(), currentUser.getId());
        return new ExportResult(merged, base + "-ISMS-3FM-012.pdf");
    }

    /** จัดกลุ่มไฟล์แนบตาม 7 หมวด (ตามลำดับ) + ของ RollbackRequest → หมวด ROLLBACK_PLAN */
    private List<AttachmentPdfMerger.Group> buildAttachmentGroups(ChangeRequest cr) {
        Map<AttachmentCategory, List<Attachments>> byCat = new LinkedHashMap<>();
        for (AttachmentCategory c : CATEGORY_ORDER) {
            byCat.put(c, new ArrayList<>());
        }

        // ไฟล์แนบของคำร้อง
        for (Attachments a : attachmentRepository.findByChangeRequestChangeId(cr.getChangeId())) {
            AttachmentCategory c = a.getCategory() == null ? AttachmentCategory.GENERAL : a.getCategory();
            if (byCat.containsKey(c)) {
                byCat.get(c).add(a);
            }
        }
        // ไฟล์แนบที่ผูกกับ RollbackRequest ของคำร้องนี้ → หมวด ROLLBACK_PLAN
        for (RollbackRequest rb : rollbackRequestRepository.findByChangeRequestChangeId(cr.getChangeId())) {
            for (Attachments a : attachmentRepository.findByRollbackRequestRollbackId(rb.getRollbackId())) {
                byCat.get(AttachmentCategory.ROLLBACK_PLAN).add(a);
            }
        }

        List<AttachmentPdfMerger.Group> groups = new ArrayList<>();
        for (AttachmentCategory c : CATEGORY_ORDER) {
            List<Attachments> list = byCat.get(c);
            if (list.isEmpty()) {
                continue;
            }
            list.sort(Comparator.comparing(Attachments::getUploadedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            List<AttachmentPdfMerger.Item> items = new ArrayList<>();
            for (Attachments a : list) {
                byte[] bytes = readAttachment(a);
                if (bytes != null) {
                    items.add(new AttachmentPdfMerger.Item(a.getFileName(), bytes));
                }
            }
            if (!items.isEmpty()) {
                groups.add(new AttachmentPdfMerger.Group(CATEGORY_LABELS.get(c), items));
            }
        }
        return groups;
    }

    /** อ่านไฟล์จาก upload dir (กัน path traversal) — คืน null ถ้าอ่านไม่ได้ */
    private byte[] readAttachment(Attachments a) {
        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            String stored = a.getFilePath() == null ? "" : a.getFilePath();
            Path raw = Paths.get(stored);
            // filePath อาจถูกเก็บเป็น "uploads/xxx" (relative) หรือ absolute
            Path target = raw.isAbsolute()
                    ? raw.normalize()
                    : Paths.get("").toAbsolutePath().resolve(raw).normalize();
            if (!target.startsWith(base)) {
                // เผื่อกรณีเก็บเป็นชื่อไฟล์เปล่า ๆ → ลอง resolve ใต้ upload-dir
                Path alt = base.resolve(raw).normalize();
                if (alt.startsWith(base)) {
                    target = alt;
                } else {
                    log.error("พาธไฟล์แนบไม่ปลอดภัย (ปฏิเสธ): {}", stored);
                    return null;
                }
            }
            if (!Files.exists(target)) {
                log.error("ไม่พบไฟล์แนบ: {}", target);
                return null;
            }
            return Files.readAllBytes(target);
        } catch (Exception ex) {
            log.error("อ่านไฟล์แนบ '{}' ไม่สำเร็จ: {}", a.getFileName(), ex.getMessage());
            return null;
        }
    }

    private void warmUpForRender(ChangeRequest cr) {
        cr.getRequester();
        cr.getSystem();
        cr.getSponsorSystemAdmin();
        cr.getAcknowledgedBy();
        if (cr.getImpactAnalysis() != null) {
            cr.getImpactAnalysis().getAnalyzedBy();
            cr.getImpactAnalysis().getReviewedBy();
        }
        if (cr.getMeeting() != null) {
            cr.getMeeting().getMeetingId();
        }
        cr.getAttachments().size();
        cr.getApprovals().forEach(a -> a.getApprover());
        cr.getExecutionResults().forEach(e -> e.getExecutedBy());
        cr.getChangeRequestAssignees().forEach(a -> a.getUser());
        cr.getStatusHistories().forEach(h -> h.getChangedBy());
    }
}
