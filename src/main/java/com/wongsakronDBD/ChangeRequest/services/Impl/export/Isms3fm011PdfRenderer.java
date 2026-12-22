package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.*;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.*;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.Box;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.P1;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.P2;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.P3;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.Slot;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.TestRow;
import com.wongsakronDBD.ChangeRequest.services.Impl.export.Isms3fm011Layout.Text;
import com.wongsakronDBD.ChangeRequest.repositories.SystemOwnerAssignmentRepository;
import com.wongsakronDBD.ChangeRequest.util.ThaiDateFormatter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import java.text.BreakIterator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * เติมข้อมูลลงแบบฟอร์ม ISMS-3FM-011 (PDFBox overlay) แล้วคืนเป็น bytes ของ PDF
 * - ฟอนต์ไทย embed เอง ขนาด 14pt เท่าฟอนต์ของฟอร์มต้นฉบับ (TH SarabunPSK 14)
 * - พิกัดทุกช่องวัดจาก PDF ต้นฉบับ (ดู Isms3fm011Layout)
 * - ติ๊กถูกวาดด้วยเส้น vector
 * - ข้อความยาวเกินจำนวนเส้นขีดของฟอร์ม → ตัด + ต่อในหน้าภาคผนวก
 */
@Component
public class Isms3fm011PdfRenderer {

    private static final Logger log = LoggerFactory.getLogger(Isms3fm011PdfRenderer.class);

    private static final String BLANK_TEMPLATE = "classpath:templates/export/isms-3fm-011-blank.pdf";
    private static final float FONT_SIZE = 14f;        // เท่ากับตัวอักษรของฟอร์มต้นฉบับ
    private static final float MIN_FONT_SIZE = 10f;    // ย่อได้ถึงเท่านี้เมื่อช่องแคบ
    private static final String CONTINUED = "(ต่อในเอกสารแนบ)";
    private static final Locale TH = Locale.forLanguageTag("th-TH");
    private static final Color INK = new Color(20, 20, 20);
    private static final Color WATERMARK = new Color(120, 120, 120);

    private final String regularFontLocation;
    private final String boldFontLocation;

    @Value("${app.upload-dir:uploads/}")
    private String uploadDir = "uploads/";

    // ใช้หาผู้รับผิดชอบ (System Owner) ตามระบบ + สาย ของคำร้อง (อาจไม่มีในบริบท test)
    @Autowired(required = false)
    private SystemOwnerAssignmentRepository systemOwnerAssignmentRepository;

    // cache bytes ของไฟล์คงที่ (template/ฟอนต์) — อ่านจาก classpath ครั้งเดียว
    private volatile byte[] templateCache;
    private final Map<String, byte[]> resourceByteCache = new ConcurrentHashMap<>();

    /** ใช้ดึงเวลาแผนย้อนหลังของ Emergency (optional) — ว่างได้ในเทสต์ */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.wongsakronDBD.ChangeRequest.repositories.EmergencyPlanRepository emergencyPlanRepository;

    public Isms3fm011PdfRenderer(
            @Value("${app.export.font:classpath:fonts/THSarabunNew.ttf}") String regularFontLocation,
            @Value("${app.export.font-bold:classpath:fonts/THSarabunNew-Bold.ttf}") String boldFontLocation) {
        this.regularFontLocation = regularFontLocation;
        this.boldFontLocation = boldFontLocation;
    }

    public byte[] render(ChangeRequest cr) {
        try (PDDocument doc = Loader.loadPDF(templateBytes())) {

            PDType0Font font = loadFont(doc, regularFontLocation,
                    List.of("classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabun.ttf",
                            "classpath:fonts/Sarabun-Regular.ttf"));
            PDType0Font bold = loadFontOptional(doc, boldFontLocation,
                    List.of("classpath:fonts/THSarabunNew-Bold.ttf", "classpath:fonts/THSarabunNew-BoldItalic.ttf",
                            "classpath:fonts/Sarabun-Bold.ttf"));

            List<String> appendix = new ArrayList<>();
            fillPage1(doc, font, cr, appendix);
            fillPage2(doc, font, cr, appendix);
            fillPage3(doc, font, cr, appendix);

            overlaySignatures(doc, cr);

            if (cr.getChangeType() == ChangeType.MAJOR || cr.getChangeType() == ChangeType.EMERGENCY) {
                appendMajorRoundHistory(cr, appendix);
            }
            if (cr.getChangeType() == ChangeType.EMERGENCY) {
                appendEmergencyBackfill(cr, appendix);
            }

            if (!appendix.isEmpty()) {
                appendAppendix(doc, font, bold, cr, appendix);
            }
            applyWatermark(doc, font, cr.getStatus());

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ PDF ไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    /* ============================== ลายเซ็นผู้ใช้ ============================== */

    /** วางรูปลายเซ็นทับในช่องลงนามของฟอร์ม (เฉพาะผู้ใช้ที่มีลายเซ็น) */
    private void overlaySignatures(PDDocument doc, ChangeRequest cr) {
        if (doc.getNumberOfPages() < 3) {
            return;
        }
        drawSignature(doc, doc.getPage(0), P1.SIGN_REQ_NAME, cr.getRequester(), -4f);
        // ลายเซ็น "ผู้อนุมัติคำร้อง" (หน้า 1) — ต้องเป็น "คนเดียวกับชื่อที่พิมพ์":
        //  - ผู้ร้องภายนอก → ผู้ลงนามกำกับ (sponsorSystemAdmin)
        //  - ผู้ร้องภายใน + มีผลพิจารณา → ผู้พิจารณารับคำร้อง (initialDecidedBy)
        User p1Approver;
        if (Boolean.TRUE.equals(cr.getExternalRequester())) {
            p1Approver = cr.getSponsorSystemAdmin();
        } else if (cr.getInitialDecision() == InitialDecision.APPROVED
                || cr.getInitialDecision() == InitialDecision.REJECTED) {
            p1Approver = cr.getInitialDecidedBy();
        } else {
            p1Approver = null;
        }
        drawSignature(doc, doc.getPage(0), P1.SIGN_APPROVER_NAME, p1Approver, -4f);
        ImpactAnalyses ia = cr.getImpactAnalysis();
        if (ia != null) {
            User so = ia.getAnalyzedBy();
            // ช่อง "ผู้ดูแลระบบ (Hardware, Application)" = ลายเซ็น System Owner เท่านั้น
            // ถ้าผู้กรอกวิเคราะห์เป็น Change Manager จะไม่ลงช่องนี้ (ลงช่อง Change Manager ตอนทบทวนแทน)
            if (!isChangeManager(so)) {
                drawSignature(doc, doc.getPage(1), P2.SIGN_SO_NAME, so, -2f);
            }
            drawSignature(doc, doc.getPage(1), P2.SIGN_CM_NAME, ia.getReviewedBy(), -2f);
        }
        drawSignature(doc, doc.getPage(2), P3.APPROVER_NAME, latestApprover(cr), -2f);
        User ackUser;
        if (cr.getChangeType() == ChangeType.MAJOR) {
            ackUser = latestCabSigner(cr);
        } else if (cr.getChangeType() == ChangeType.EMERGENCY) {
            ackUser = latestApprover(cr);
        } else {
            ackUser = cr.getAcknowledgedBy();
        }
        drawSignature(doc, doc.getPage(2), P3.ACK_NAME, ackUser, -2f);
    }

    /** System Owner ที่ถูกมอบหมายของ (ระบบ + สาย) ตาม changeCategory ของคำร้อง */
    private User resolveDomainOwner(ChangeRequest cr) {
        if (cr.getSystem() == null) {
            return null;
        }
        if (cr.getChangeCategory() != null && systemOwnerAssignmentRepository != null) {
            try {
                List<SystemOwnerAssignment> list =
                        systemOwnerAssignmentRepository.findBySystemSystemId(cr.getSystem().getSystemId());
                User pick = null;
                for (SystemOwnerAssignment a : list) {
                    if (a.getOwnershipType() == cr.getChangeCategory() && a.getUser() != null) {
                        if (pick == null || (a.getUser().getFullName() != null && pick.getFullName() != null
                                && a.getUser().getFullName().compareTo(pick.getFullName()) < 0)) {
                            pick = a.getUser();
                        }
                    }
                }
                if (pick != null) {
                    return pick;
                }
            } catch (Exception ex) {
                log.warn("หาผู้รับผิดชอบตาม assignment ไม่สำเร็จ: {}", ex.getMessage());
            }
        }
        return cr.getSystem().getSystemOwn(); // fallback: เจ้าของระบบเดิม
    }

    /** <ตำแหน่ง> (<Hardware/Application>) */
    private String positionWithDomain(User u, ChangeRequest cr) {
        String pos = blankIfNull(u.getPosition());
        String dom = cr.getChangeCategory() == ChangeCategory.HARDWARE ? "Hardware"
                : cr.getChangeCategory() == ChangeCategory.APPLICATION ? "Application" : "";
        if (dom.isEmpty()) {
            return pos;
        }
        return pos.isEmpty() ? "(" + dom + ")" : pos + " (" + dom + ")";
    }

    private User latestApprover(ChangeRequest cr) {
        if (cr.getApprovals() == null) {
            return null;
        }
        return cr.getApprovals().stream()
                .filter(a -> a.getDecision() == ApprovalDecision.APPROVED)
                .max(Comparator.comparing(a -> a.getDecidedAt() == null ? LocalDateTime.MIN : a.getDecidedAt()))
                .map(Approvals::getApprover)
                .orElse(null);
    }

    private static boolean isChangeManager(User u) {
        return u != null && u.getRoles() != null && u.getRoles().stream()
                .anyMatch(r -> r.getRole() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.Role.CHANGE_MANAGER);
    }

    /** ผู้ลงนามรับทราบฝั่ง CAB ของ Major (approval ล่าสุดที่ APPROVED ซึ่งคือ CAB_ACK) */
    private User latestCabSigner(ChangeRequest cr) {
        if (cr.getChangeType() != ChangeType.MAJOR) {
            return null;
        }
        return safeList(cr.getApprovals()).stream()
                .filter(a -> a.getDecision() == ApprovalDecision.APPROVED && a.getApprover() != null)
                .max(Comparator.comparing(a -> a.getDecidedAt() == null ? LocalDateTime.MIN : a.getDecidedAt()))
                .map(Approvals::getApprover)
                .orElse(null);
    }

    private void drawSignature(PDDocument doc, PDPage page, Text anchor, User user) {
        drawSignature(doc, page, anchor, user, 0f);
    }

    private void drawSignature(PDDocument doc, PDPage page, Text anchor, User user, float yAdj) {
        if (user == null) {
            return;
        }
        PDImageXObject img = loadSignature(doc, user);
        if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
            return;
        }
        float lineW = anchor.w() > 0 ? anchor.w() : 150f;
        float maxH = 30f;
        float maxW = Math.min(lineW, 160f);
        float ratio = (float) img.getWidth() / img.getHeight();
        float h = maxH;
        float w = h * ratio;
        if (w > maxW) {
            w = maxW;
            h = w / ratio;
        }
        float x = anchor.x() + (lineW - w) / 2f;              // กึ่งกลางเหนือเส้นลงชื่อ
        float y = Isms3fm011Layout.PAGE_HEIGHT - anchor.y() + 1f + yAdj; // ปรับตำแหน่งละเอียดได้ (yAdj บวกขึ้น/ลบลง)
        try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.drawImage(img, x, y, w, h);
        } catch (IOException ex) {
            log.warn("วาดลายเซ็นไม่สำเร็จ ({}): {}", user.getUsername(), ex.getMessage());
        }
    }

    private PDImageXObject loadSignature(PDDocument doc, User user) {
        String path = user.getSignaturePath();
        if (path == null || path.isBlank()) {
            return null;
        }
        try {
            java.nio.file.Path base = java.nio.file.Paths.get(uploadDir).toAbsolutePath().normalize();
            java.nio.file.Path raw = java.nio.file.Paths.get(path);
            java.nio.file.Path p = raw.isAbsolute() ? raw.normalize()
                    : java.nio.file.Paths.get("").toAbsolutePath().resolve(raw).normalize();
            if (!p.startsWith(base) || !java.nio.file.Files.exists(p)) {
                return null;
            }
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(java.nio.file.Files.readAllBytes(p)));
            if (src == null) {
                return null;
            }
            // ลบพื้นหลังขาว (พิกเซลเกือบขาว → โปร่งใส)
            BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int yy = 0; yy < src.getHeight(); yy++) {
                for (int xx = 0; xx < src.getWidth(); xx++) {
                    int rgba = src.getRGB(xx, yy);
                    int a = (rgba >>> 24) & 0xFF;
                    int r = (rgba >> 16) & 0xFF;
                    int g = (rgba >> 8) & 0xFF;
                    int b = rgba & 0xFF;
                    if (a != 0 && r >= 240 && g >= 240 && b >= 240) {
                        a = 0;
                    }
                    argb.setRGB(xx, yy, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }
            return LosslessFactory.createFromImage(doc, argb);
        } catch (Exception ex) {
            log.warn("โหลดลายเซ็นไม่สำเร็จ ({}): {}", user.getUsername(), ex.getMessage());
            return null;
        }
    }

    /* ============================== PAGE 1 ============================== */
    private void fillPage1(PDDocument doc, PDType0Font font, ChangeRequest cr, List<String> appendix) throws IOException {
        User req = cr.getRequester();
        SystemsOwn sys = cr.getSystem();

        LocalDate expected = cr.getExpectedCompletionData();

        // รายละเอียด + เหตุผล (ฟอร์มระบุ "รายละเอียด พร้อมด้วยเหตุผล")
        String detailsText = blankIfNull(cr.getChangeDetails());
        String reason = blankIfNull(cr.getChangeReason());
        if (!reason.isEmpty()) {
            detailsText = (detailsText.isEmpty() ? "" : detailsText + "\n") + "เหตุผล: " + reason;
        }

        boolean external = Boolean.TRUE.equals(cr.getExternalRequester());
        String reqName = external ? cr.getExternalRequesterName() : (req == null ? null : req.getFullName());
        String reqPosition = external ? cr.getExternalRequesterPosition() : (req == null ? null : req.getPosition());
        String reqPhone = external ? cr.getExternalRequesterPhone() : (req == null ? null : req.getPhone());
        String reqEmail = external ? cr.getExternalRequesterEmail() : (req == null ? null : req.getEmail());
        String reqDepartment = external ? cr.getExternalRequesterDepartment() : (req == null ? null : req.getDepartment());

        LocalDateTime submitted = cr.getSubmittedAt();

        try (PDPageContentStream cs = new PDPageContentStream(doc, doc.getPage(0),
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.setNonStrokingColor(INK);

            text(cs, font, P1.CHANGE_ID, cr.getChangeCode());
            text(cs, font, P1.INCIDENT_ID, cr.getIncidentId());
            text(cs, font, P1.REQ_NAME, reqName);
            text(cs, font, P1.REQ_POSITION, reqPosition);
            text(cs, font, P1.SYSTEM_NAME, sys == null ? null : sys.getName());
            text(cs, font, P1.REQ_PHONE, reqPhone);
            text(cs, font, P1.REQ_DEPARTMENT, reqDepartment);
            text(cs, font, P1.REQ_EMAIL, reqEmail);
            textC(cs, font, P1.EXPECT_DAY, ThaiDateFormatter.day(expected));
            textC(cs, font, P1.EXPECT_MONTH, ThaiDateFormatter.month(expected));
            textC(cs, font, P1.EXPECT_YEAR, ThaiDateFormatter.year(expected));

            // รายละเอียด: บรรทัดแรกต่อจากหัวข้อ แล้วไล่ตามเส้นขีดทั้ง 18 เส้น
            flow(cs, font, detailsText, P1.DETAILS, "รายละเอียดการเปลี่ยนแปลง (พร้อมเหตุผล):", appendix);

            // ความเร่งด่วน
            if (cr.getUrgencyLevel() == UrgencyLevel.URGENT) tick(cs, P1.URGENT);
            else if (cr.getUrgencyLevel() == UrgencyLevel.NON_URGENT) tick(cs, P1.NON_URGENT);

            // ลงชื่อผู้ร้องขอ + วันที่/เวลา (ไม่พิมพ์ชื่อบนเส้น — คงไว้เฉพาะบรรทัดในวงเล็บของฟอร์ม)
            if (reqName != null && !reqName.isBlank()) {
                textC(cs, font, P1.SIGN_REQ_NAME_PAREN, reqName);
            }
            textC(cs, font, P1.SIGN_REQ_DATE_D, ThaiDateFormatter.day(submitted));
            textC(cs, font, P1.SIGN_REQ_DATE_M, ThaiDateFormatter.month(submitted));
            textC(cs, font, P1.SIGN_REQ_DATE_Y, ThaiDateFormatter.year(submitted));
            textC(cs, font, P1.SIGN_REQ_TIME, submitted == null ? "" : ThaiDateFormatter.clock(submitted.toLocalTime()));

            // ช่องผู้อนุมัติคำร้อง (หน้า 1)
            //  - ผู้ร้องภายนอก: ใช้ผู้ลงนามกำกับ (sponsorSystemAdmin) ตามเดิม
            //  - ผู้ร้องภายใน: ใช้ System Owner ที่ถูกมอบหมายของ "ระบบ + สาย (Hardware/Application)" ตามที่คำร้องชี้
            if (external) {
                User sponsor = cr.getSponsorSystemAdmin();
                String sponsorName = sponsor == null ? null : sponsor.getFullName();
                textC(cs, font, P1.SIGN_APPROVER_NAME_PAREN, sponsorName);
                textC(cs, font, P1.SIGN_APPROVER_POSITION, sponsor == null ? null : sponsor.getPosition());
                LocalDateTime signedAt = cr.getSponsorSignedAt();
                textC(cs, font, P1.SIGN_APPROVER_DATE_D, ThaiDateFormatter.day(signedAt));
                textC(cs, font, P1.SIGN_APPROVER_DATE_M, ThaiDateFormatter.month(signedAt));
                textC(cs, font, P1.SIGN_APPROVER_DATE_Y, ThaiDateFormatter.year(signedAt));
                textC(cs, font, P1.SIGN_APPROVER_TIME, signedAt == null ? "" : ThaiDateFormatter.clock(signedAt.toLocalTime()));
            } else if (cr.getInitialDecision() == InitialDecision.APPROVED || cr.getInitialDecision() == InitialDecision.REJECTED) {
                // ผู้ร้องภายใน: แสดงเฉพาะเมื่อมีผลพิจารณารับคำร้องจริงแล้วเท่านั้น (PENDING/NULL = เว้นว่าง)
                User decider = cr.getInitialDecidedBy();
                if (decider != null) {
                    textC(cs, font, P1.SIGN_APPROVER_NAME_PAREN, decider.getFullName());
                    textC(cs, font, P1.SIGN_APPROVER_POSITION, positionWithDomain(decider, cr));
                    LocalDateTime at = cr.getInitialDecidedAt();
                    textC(cs, font, P1.SIGN_APPROVER_DATE_D, ThaiDateFormatter.day(at));
                    textC(cs, font, P1.SIGN_APPROVER_DATE_M, ThaiDateFormatter.month(at));
                    textC(cs, font, P1.SIGN_APPROVER_DATE_Y, ThaiDateFormatter.year(at));
                    textC(cs, font, P1.SIGN_APPROVER_TIME, at == null ? "" : ThaiDateFormatter.clock(at.toLocalTime()));
                }
            }
        }
    }

    /* ============================== PAGE 2 ============================== */
    private void fillPage2(PDDocument doc, PDType0Font font, ChangeRequest cr, List<String> appendix) throws IOException {
        ImpactAnalyses ia = cr.getImpactAnalysis();
        List<Attachments> atts = safeList(cr.getAttachments());
        boolean hasChangePlan = hasAttachment(atts, AttachmentCategory.CHANGE_PLAN);
        boolean hasRollbackPlan = hasAttachment(atts, AttachmentCategory.ROLLBACK_PLAN);

        try (PDPageContentStream cs = new PDPageContentStream(doc, doc.getPage(1),
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.setNonStrokingColor(INK);

            flow(cs, font, ia == null ? "" : ia.getAffectedSystems(), P2.AFFECTED,
                    "ระบบหรือบริการที่ได้รับผลกระทบ:", appendix);
            flow(cs, font, ia == null ? "" : ia.getRisks(), P2.RISKS,
                    "ภาวะเสี่ยง:", appendix);
            flow(cs, font, ia == null ? "" : ia.getMitigationMeasures(), P2.MITIGATION,
                    "มาตรการที่ต้องนำมาใช้เพื่อป้องกัน:", appendix);

            // ประเภทระบบงาน (Hardware / Application)
            if (ia != null && ia.getSystemCategory() == SystemCategory.HARDWARE) tick(cs, P2.HARDWARE);
            else if (ia != null && ia.getSystemCategory() == SystemCategory.APPLICATION) tick(cs, P2.APPLICATION);

            // แผนการดำเนินงานและแผนกู้คืน (ติ๊กตาม flag หรือมีไฟล์แนบจริง) — ไม่เขียนทับข้อความของฟอร์ม
            if ((ia != null && ia.isHasChangePlan()) || hasChangePlan) tick(cs, P2.PLAN_CHANGE);
            if (ia != null && ia.isHasBackupPlan()) tick(cs, P2.PLAN_BACKUP);
            if (hasRollbackPlan || (ia != null && ia.isHasRollbackPlan())) tick(cs, P2.PLAN_ROLLBACK);
            if (ia != null) {
                String other = blankIfNull(ia.getOtherDetail()).isEmpty()
                        ? ia.getChangePlanDetail() : ia.getOtherDetail();
                if (!blankIfNull(other).isEmpty()) {
                    tick(cs, P2.PLAN_OTHER);
                    text(cs, font, P2.OTHER_TEXT, other);
                }
            }

            // ระดับผลกระทบ / ความเร่งด่วน / ประเภท
            if (cr.getImpactLevel() == ImpactLevel.HIGH) tick(cs, P2.IMPACT_HIGH);
            else if (cr.getImpactLevel() == ImpactLevel.MEDIUM) tick(cs, P2.IMPACT_MEDIUM);
            if (cr.getUrgencyLevel() == UrgencyLevel.URGENT) tick(cs, P2.URGENT);
            else if (cr.getUrgencyLevel() == UrgencyLevel.NON_URGENT) tick(cs, P2.NON_URGENT);
            if (cr.getChangeType() == ChangeType.EMERGENCY) tick(cs, P2.TYPE_EMERGENCY);
            else if (cr.getChangeType() == ChangeType.MAJOR) tick(cs, P2.TYPE_MAJOR);
            else if (cr.getChangeType() == ChangeType.MINOR) tick(cs, P2.TYPE_MINOR);

            // ลงชื่อผู้ดูแลระบบ (analyzedBy) + วันที่
            // ช่องนี้เป็นของ System Owner เท่านั้น — ถ้าผู้กรอกวิเคราะห์เป็น Change Manager ให้ข้าม (ไปลงช่อง CM เมื่อทบทวน)
            if (ia != null && ia.getAnalyzedBy() != null && !isChangeManager(ia.getAnalyzedBy())) {
                User so = ia.getAnalyzedBy();
                textC(cs, font, P2.SIGN_SO_NAME_PAREN, so.getFullName());
                textC(cs, font, P2.SIGN_SO_POSITION, so.getPosition());
                textDate(cs, font, P2.SIGN_SO_DATE_D, P2.SIGN_SO_DATE_M, P2.SIGN_SO_DATE_Y, ia.getAnalyzedAt());
            }

            // ลงชื่อ Change Manager (reviewedBy) + วันที่
            User cm = ia == null ? null : ia.getReviewedBy();
            if (cm != null) {
                textC(cs, font, P2.SIGN_CM_NAME_PAREN, cm.getFullName());
                textC(cs, font, P2.SIGN_CM_POSITION, cm.getPosition());
                textDate(cs, font, P2.SIGN_CM_DATE_D, P2.SIGN_CM_DATE_M, P2.SIGN_CM_DATE_Y, ia.getReviewedAt());
            }
        }
    }

    /* ============================== PAGE 3 ============================== */
    private void fillPage3(PDDocument doc, PDType0Font font, ChangeRequest cr, List<String> appendix) throws IOException {
        List<Attachments> atts = safeList(cr.getAttachments());
        ExecutionResults exec = latestExecution(cr);
        Approvals approval = latestDecision(cr);
        // copy ก่อน sort: List.of() เป็น immutable และไม่ควรแก้ list ของ entity
        List<ChangeRequestAssignee> assignees = new ArrayList<>(safeList(cr.getChangeRequestAssignees()));
        ChangeMeeting meeting = cr.getMeeting();

        try (PDPageContentStream cs = new PDPageContentStream(doc, doc.getPage(2),
                PDPageContentStream.AppendMode.APPEND, true, true)) {
            cs.setNonStrokingColor(INK);

            // การจัดประชุมสรุปผล (Emergency: เว้นว่างทั้งแถว)
            if (cr.getChangeType() != ChangeType.EMERGENCY) {
                LocalDate md = meeting == null ? null : meeting.getMeetingDate();
                textC(cs, font, P3.MEET_DATE_D, ThaiDateFormatter.day(md));
                textC(cs, font, P3.MEET_DATE_M, ThaiDateFormatter.month(md));
                textC(cs, font, P3.MEET_DATE_Y, ThaiDateFormatter.year(md));
                textC(cs, font, P3.MEET_TIME, meeting == null || meeting.getMeetingTime() == null
                        ? "" : ThaiDateFormatter.clock(meeting.getMeetingTime()));
                text(cs, font, P3.MEET_LOCATION, meeting == null ? null : meeting.getLocation());
                text(cs, font, P3.MEET_OTHER, meeting == null ? null : meeting.getOtherNote());
            }

            // อนุมัติโดย (Minor/Emergency = Service Owner; Major = มติ CAB)
            if (approval != null && approval.getApprover() != null) {
                User ap = approval.getApprover();
                textC(cs, font, P3.APPROVER_NAME_PAREN, ap.getFullName());
                String pos = blankIfNull(ap.getPosition());
                if (cr.getChangeType() == ChangeType.MAJOR) {
                    pos = pos.isEmpty() ? "อนุมัติตามมติ CAB" : pos + " · อนุมัติตามมติ CAB";
                }
                textC(cs, font, P3.APPROVER_POSITION, pos);
                textDate(cs, font, P3.APPROVER_DATE_D, P3.APPROVER_DATE_M, P3.APPROVER_DATE_Y, approval.getDecidedAt());
                if (approval.getDecision() == ApprovalDecision.REJECTED) {
                    String r = blankIfNull(approval.getReason());
                    flow(cs, font, "ไม่อนุมัติ" + (r.isEmpty() ? "" : " เหตุผล: " + r),
                            P3.REJECT_NOTE, "เหตุผลที่ไม่อนุมัติ:", appendix);
                }
            }
            // Emergency: อนุมัติย้อนหลัง → เติมข้อความในพื้นที่ว่างใต้ชื่อผู้อนุมัติ
            if (cr.getChangeType() == ChangeType.EMERGENCY
                    && approval != null && Boolean.TRUE.equals(approval.getRetroactive())) {
                flow(cs, font, "อนุมัติย้อนหลังตามหนังสือแนบ", P3.REJECT_NOTE, "หมายเหตุ:", appendix);
            }

            // Assignee สูงสุด 3 คน
            List<Text> nameSlots = List.of(P3.ASSIGNEE1_NAME, P3.ASSIGNEE2_NAME, P3.ASSIGNEE3_NAME);
            List<Text> dutySlots = List.of(P3.ASSIGNEE1_DUTY, P3.ASSIGNEE2_DUTY, P3.ASSIGNEE3_DUTY);
            assignees.sort(Comparator.comparing(ChangeRequestAssignee::getAssignedAt,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            int shown = Math.min(3, assignees.size());
            for (int i = 0; i < shown; i++) {
                ChangeRequestAssignee link = assignees.get(i);
                User u = link.getUser();
                text(cs, font, nameSlots.get(i), u == null ? "" : u.getFullName());
                String duty = dutyOf(link);
                // เยื้องขวาเล็กน้อยไม่ให้ชนกับ label "หน้าที่" ที่พิมพ์มากับฟอร์ม
                Text dSlot = dutySlots.get(i);
                Text dutyAt = new Text(dSlot.x() + 14f, dSlot.y(), Math.max(10f, dSlot.w() - 14f));
                text(cs, font, dutyAt, duty.isEmpty() ? "-" : duty);
            }
            if (assignees.size() > 3) {
                text(cs, font, P3.ASSIGNEE_MORE, "(และอีก " + (assignees.size() - 3) + " คน ดูเอกสารแนบ)", 11f);
                appendix.add("รายชื่อผู้รับผิดชอบทั้งหมด (" + assignees.size() + " คน):");
                int n = 1;
                for (ChangeRequestAssignee a : assignees) {
                    User u = a.getUser();
                    String duty = dutyOf(a);
                    appendix.add("  " + (n++) + ". " + (u == null ? "-" : blankIfNull(u.getFullName()))
                            + "   หน้าที่: " + (duty.isEmpty() ? "-" : duty));
                }
                appendix.add("");
            }

            // ผลการดำเนินงาน
            if (exec != null) {
                boolean success = Boolean.TRUE.equals(exec.getSuccess());
                if (success) tick(cs, P3.SUCCESS);
                else {
                    kick(cs, P3.FAILED);
                    // "สาเหตุ: ____" และเส้นขีดบรรทัดถัดไปคือสาเหตุเดียวกัน
                    flow(cs, font, exec.getFailureReason(), P3.FAIL_REASON, "สาเหตุที่ดำเนินการไม่สำเร็จ:", appendix);
                }
                if (exec.getExecutedBy() != null) text(cs, font, P3.RESULT_BY_NAME, exec.getExecutedBy().getFullName());
                // "ดำเนินการโดย ... วันที่" ใช้ executionDate ก่อน ถ้าไม่มีจึงใช้ executedAt
                LocalDate execDate = exec.getExecutionDate() != null ? exec.getExecutionDate()
                        : (exec.getExecutedAt() != null ? exec.getExecutedAt().toLocalDate() : null);
                textDate(cs, font, P3.RESULT_DATE_D, P3.RESULT_DATE_M, P3.RESULT_DATE_Y, execDate);
            }

            // การทดสอบ 3 ชุด
            fillTests(cs, font, exec, appendix);

            // บันทึกผล / ข้อเสนอแนะ
            flow(cs, font, recordText(exec), P3.RECORD, "บันทึกผล/ข้อเสนอแนะ:", appendix);

            // เอกสารแนบ
            if (hasAttachment(atts, AttachmentCategory.EXECUTION_RESULT)) tick(cs, P3.ATTACH_EXEC);
            if (hasAttachment(atts, AttachmentCategory.TEST_RESULT)) tick(cs, P3.ATTACH_TEST);

            // ลงนามผู้รับทราบ (Major = CAB; Emergency = Service Owner; อื่น ๆ = Service Owner ที่ acknowledged)
            User ack;
            java.time.LocalDateTime ackAt = cr.getAcknowledgedAt();
            if (cr.getChangeType() == ChangeType.MAJOR) {
                ack = latestCabSigner(cr);
                Approvals decision = latestDecision(cr);
                if (decision != null) ackAt = decision.getDecidedAt();
            } else if (cr.getChangeType() == ChangeType.EMERGENCY) {
                ack = latestApprover(cr);
                Approvals decision = latestDecision(cr);
                if (decision != null) ackAt = decision.getDecidedAt();
            } else {
                ack = cr.getAcknowledgedBy();
            }
            if (ack != null) {
                textC(cs, font, P3.ACK_NAME_PAREN, ack.getFullName());
                textC(cs, font, P3.ACK_POSITION, ack.getPosition());
                textDate(cs, font, P3.ACK_DATE_D, P3.ACK_DATE_M, P3.ACK_DATE_Y, ackAt);
            }
        }
    }

    private String dutyOf(ChangeRequestAssignee link) {
        String duty = blankIfNull(link.getDuty());
        if (duty.isEmpty() && link.getUser() != null) duty = blankIfNull(link.getUser().getPosition());
        return duty;
    }

    private void fillTests(PDPageContentStream cs, PDType0Font font, ExecutionResults exec, List<String> appendix)
            throws IOException {
        if (exec == null) return;
        // เจ้าของระบบ
        testRow(cs, font, P3.TEST_OWNER, exec.getTestByOwnerPerformed(), exec.getTestByOwnerTestResult(),
                exec.getTestByOwnerTesterName(), exec.getTestByOwnerCondition(),
                "เงื่อนไขการทดสอบโดยเจ้าของระบบ:", appendix);
        textDate(cs, font, P3.TEST_OWNER.dateD(), P3.TEST_OWNER.dateM(), P3.TEST_OWNER.dateY(), exec.getTestByOwnerDate());
        // ผู้ใช้
        testRow(cs, font, P3.TEST_USER, exec.getTestByUserPerformed(), exec.getTestByUserTestResult(),
                exec.getTestByUserTesterName(), exec.getTestByUserCondition(),
                "เงื่อนไขการทดสอบโดยผู้ใช้:", appendix);
        textDate(cs, font, P3.TEST_USER.dateD(), P3.TEST_USER.dateM(), P3.TEST_USER.dateY(), exec.getTestByUserDate());
        // Security
        testRow(cs, font, P3.TEST_SECURITY, exec.getTestSecurityPerformed(), exec.getTestSecurityTestResult(),
                exec.getTestSecurityTesterName(), exec.getTestSecurityCondition(),
                "เงื่อนไขการทดสอบด้าน Security:", appendix);
        textDate(cs, font, P3.TEST_SECURITY.dateD(), P3.TEST_SECURITY.dateM(), P3.TEST_SECURITY.dateY(), exec.getTestSecurityDate());
    }

    private void testRow(PDPageContentStream cs, PDType0Font font, TestRow row, Boolean performed, TestResult result,
                         String testerName, String condition, String appendixTitle, List<String> appendix)
            throws IOException {
        if (performed == null && result == null) return;
        // ติ๊ก "ใช่/ไม่ใช่" ว่ามีการทดสอบหรือไม่
        tick(cs, Boolean.FALSE.equals(performed) ? row.unused() : row.used());
        if (result != null) {
            switch (result) {
                case PASSED -> tick(cs, row.pass());
                case FAILED -> tick(cs, row.fail());
                case NOT_TESTED -> tick(cs, row.none());
                case PASSED_WITH_CONDITIONS -> tick(cs, row.cond());
            }
        }
        text(cs, font, row.tester(), testerName);
        if (result == TestResult.PASSED_WITH_CONDITIONS) {
            // เงื่อนไขเขียนต่อได้ 2 เส้น (เส้นหลัง "ผ่านแบบมีเงื่อนไข" และเส้นใต้)
            flow(cs, font, condition, row.condLines(), appendixTitle, appendix);
        }
    }

    /* ============================ watermark ============================ */
    private void applyWatermark(PDDocument doc, PDType0Font font, ChangeStatus status) throws IOException {
        if (status == null) return;
        String label = switch (status) {
            case DRAFT -> "ฉบับร่าง";
            case CANCELLED -> "ยกเลิกแล้ว";
            case REJECTED -> "ไม่อนุมัติ";
            case CLOSED_FAILED -> "ปิดโดยไม่สำเร็จ";
            default -> null;
        };
        if (label == null) return;

        String s = safe(font, label);
        float size = 72f;
        float w = width(font, size, s);
        double angle = Math.toRadians(45);
        // วางกึ่งกลางหน้ากระดาษ
        float dx = -w / 2f, dy = -size * 0.3f;
        float ox = Isms3fm011Layout.PAGE_WIDTH / 2f + (float) (dx * Math.cos(angle) - dy * Math.sin(angle));
        float oy = Isms3fm011Layout.PAGE_HEIGHT / 2f + (float) (dx * Math.sin(angle) + dy * Math.cos(angle));

        PDExtendedGraphicsState gs = new PDExtendedGraphicsState();
        gs.setNonStrokingAlphaConstant(0.25f);   // โปร่งใส ไม่บังข้อความของฟอร์ม

        for (PDPage page : doc.getPages()) {
            try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.saveGraphicsState();
                cs.setGraphicsStateParameters(gs);
                cs.setNonStrokingColor(WATERMARK);
                cs.beginText();
                cs.setFont(font, size);
                cs.setTextMatrix(Matrix.getRotateInstance(angle, ox, oy));
                cs.showText(s);
                cs.endText();
                cs.restoreGraphicsState();
            }
        }
    }

    /* ============================ appendix ============================ */
    private PDPage newAppendixPage(PDDocument doc) {
        PDPage page = new PDPage(new PDRectangle(Isms3fm011Layout.PAGE_WIDTH, Isms3fm011Layout.PAGE_HEIGHT));
        doc.addPage(page);
        return page;
    }

    private void appendAppendix(PDDocument doc, PDType0Font font, PDType0Font bold, ChangeRequest cr, List<String> lines)
            throws IOException {
        final float top = 62f;       // ระยะจากขอบบน (baseline หัวข้อ)
        final float bottom = 782f;   // baseline ล่างสุดที่ใช้ได้
        PDPage page = newAppendixPage(doc);
        PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true);
        try {
            cs.setNonStrokingColor(INK);
            drawRaw(cs, bold != null ? bold : font, 16f, 50f, top,
                    "ภาคผนวก (เอกสารแนบ) — " + blankIfNull(cr.getChangeCode()));
            float y = top + 24f;

            for (String line : lines) {
                List<String> wrapped = wrap(font, FONT_SIZE, line, new float[]{495f});
                if (wrapped.isEmpty()) wrapped = List.of("");
                for (String w : wrapped) {
                    if (y > bottom) {
                        cs.close();
                        page = newAppendixPage(doc);
                        cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true);
                        cs.setNonStrokingColor(INK);
                        y = top;
                    }
                    if (!w.isEmpty()) drawRaw(cs, font, FONT_SIZE, 50f, y, w);
                    y += Isms3fm011Layout.LINE_HEIGHT;
                }
            }
        } finally {
            cs.close();
        }
    }

    /* ============================ primitives ============================ */
    private void drawRaw(PDPageContentStream cs, PDType0Font font, float size, float x, float yTop, String value)
            throws IOException {
        String v = safe(font, value);
        if (v.isEmpty()) return;
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, Isms3fm011Layout.PAGE_HEIGHT - yTop);
        cs.showText(v);
        cs.endText();
    }

    private void text(PDPageContentStream cs, PDType0Font font, Text at, String value) throws IOException {
        draw(cs, font, at, value, false, FONT_SIZE);
    }

    private void text(PDPageContentStream cs, PDType0Font font, Text at, String value, float size) throws IOException {
        draw(cs, font, at, value, false, size);
    }

    /** จัดกึ่งกลางในความกว้างของช่อง (ชื่อในวงเล็บ / วันที่ / เวลา) */
    private void textC(PDPageContentStream cs, PDType0Font font, Text at, String value) throws IOException {
        draw(cs, font, at, value, true, FONT_SIZE);
    }

    /**
     * เขียนข้อความลงช่อง: ถ้ากว้างเกินช่องจะย่อฟอนต์ (ไม่ต่ำกว่า MIN_FONT_SIZE) แล้วตัดปลายด้วย "…" เป็นทางสุดท้าย
     * ค่า null/ว่าง → ไม่วาดอะไร (ไม่ทับเส้นขีดเดิม)
     */
    private void draw(PDPageContentStream cs, PDType0Font font, Text at, String value, boolean center, float size)
            throws IOException {
        String v = safe(font, blankIfNull(value));
        if (v.isEmpty()) return;
        float x = at.x();
        if (at.w() > 0) {
            float w = width(font, size, v);
            if (w > at.w()) {
                size = Math.max(MIN_FONT_SIZE, size * at.w() / w);
                w = width(font, size, v);
                if (w > at.w()) {
                    v = truncate(font, size, v, at.w());
                    w = width(font, size, v);
                }
            }
            if (center) x = at.x() + Math.max(0f, (at.w() - w) / 2f);
        }
        drawRaw(cs, font, size, x, at.y(), v);
    }

    /** เขียนข้อความยาวตามบรรทัด (slot) ของฟอร์ม ถ้าเกินให้ปิดท้าย "(ต่อในเอกสารแนบ)" และส่งข้อความเต็มไปภาคผนวก */
    private void flow(PDPageContentStream cs, PDType0Font font, String value, List<Slot> slots,
                      String appendixTitle, List<String> appendix) throws IOException {
        String v = blankIfNull(value);
        if (v.isEmpty() || slots.isEmpty()) return;

        float[] widths = new float[slots.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = slots.get(i).width();

        List<String> lines = wrap(font, FONT_SIZE, v, widths);
        if (lines.size() > slots.size()) {
            lines = new ArrayList<>(lines.subList(0, slots.size()));
            int last = slots.size() - 1;
            lines.set(last, withSuffix(font, FONT_SIZE, lines.get(last), CONTINUED, widths[last]));
            appendix.add(appendixTitle);
            for (String p : v.replace("\r", "").split("\n", -1)) appendix.add(p);
            appendix.add("");
        }
        for (int i = 0; i < lines.size(); i++) {
            Slot s = slots.get(i);
            drawRaw(cs, font, FONT_SIZE, s.x(), s.y(), lines.get(i));
        }
    }

    private void textDate(PDPageContentStream cs, PDType0Font font, Text d, Text m, Text y,
                          LocalDateTime value) throws IOException {
        textC(cs, font, d, ThaiDateFormatter.day(value));
        textC(cs, font, m, ThaiDateFormatter.month(value));
        textC(cs, font, y, ThaiDateFormatter.year(value));
    }

    private void textDate(PDPageContentStream cs, PDType0Font font, Text d, Text m, Text y,
                          LocalDate value) throws IOException {
        textC(cs, font, d, ThaiDateFormatter.day(value));
        textC(cs, font, m, ThaiDateFormatter.month(value));
        textC(cs, font, y, ThaiDateFormatter.year(value));
    }

    /** วาดเครื่องหมายถูก (vector) ในกล่องติ๊ก */
    private void tick(PDPageContentStream cs, Box b) throws IOException {
        cs.saveGraphicsState();
        cs.setStrokingColor(INK);
        cs.setLineWidth(1.3f);
        float x = b.x(), y = b.y(), w = b.w(), h = b.h();
        cs.moveTo(x + 0.18f * w, y + 0.48f * h);
        cs.lineTo(x + 0.42f * w, y + 0.18f * h);
        cs.lineTo(x + 0.85f * w, y + 0.85f * h);
        cs.stroke();
        cs.restoreGraphicsState();
    }

    /** วาดกากบาท (กรณีไม่สำเร็จ) */
    private void kick(PDPageContentStream cs, Box b) throws IOException {
        cs.saveGraphicsState();
        cs.setStrokingColor(INK);
        cs.setLineWidth(1.3f);
        float x = b.x(), y = b.y(), w = b.w(), h = b.h();
        cs.moveTo(x + 0.2f * w, y + 0.2f * h);
        cs.lineTo(x + 0.8f * w, y + 0.8f * h);
        cs.moveTo(x + 0.8f * w, y + 0.2f * h);
        cs.lineTo(x + 0.2f * w, y + 0.8f * h);
        cs.stroke();
        cs.restoreGraphicsState();
    }

    /* ============================ text helpers ============================ */

    static List<String> wrap(PDType0Font font, float size, String value, float startX, float rightEdge) {
        return wrap(font, size, value, new float[]{rightEdge - startX});
    }

    /**
     * ตัดบรรทัดตามความกว้าง (pt) ของแต่ละบรรทัด (บรรทัดที่เกินจำนวน widths ใช้ค่าสุดท้าย)
     * - ตัดคำไทยด้วย BreakIterator (ภาษาไทยไม่มีช่องว่างคั่นคำ ของเดิมตัดตามช่องว่างอย่างเดียวจึงล้นขอบ)
     * - คำเดี่ยวที่ยาวเกินบรรทัด (เช่น URL) ตัดตามตัวอักษร โดยไม่ทิ้งสระหน้าไว้ท้ายบรรทัด/วรรณยุกต์ไว้ต้นบรรทัด
     */
    static List<String> wrap(PDType0Font font, float size, String value, float[] widths) {
        List<String> out = new ArrayList<>();
        if (value == null) return out;
        String v = value.replace("\r", "");
        if (v.isEmpty()) return out;

        for (String paragraph : v.split("\n", -1)) {
            if (paragraph.isBlank()) {
                out.add("");
                continue;
            }
            BreakIterator bi = BreakIterator.getLineInstance(TH);
            bi.setText(paragraph);
            StringBuilder line = new StringBuilder();
            int start = bi.first();
            for (int end = bi.next(); end != BreakIterator.DONE; start = end, end = bi.next()) {
                String seg = paragraph.substring(start, end);
                float max = widthAt(widths, out.size());
                if (line.length() > 0 && width(font, size, (line + seg).stripTrailing()) > max) {
                    out.add(line.toString().stripTrailing());
                    line.setLength(0);
                    seg = seg.stripLeading();
                    max = widthAt(widths, out.size());
                }
                while (!seg.isEmpty() && width(font, size, seg.stripTrailing()) > max) {
                    int cut = fitPrefix(font, size, seg, max);
                    out.add(seg.substring(0, cut).stripTrailing());
                    seg = seg.substring(cut);
                    max = widthAt(widths, out.size());
                }
                line.append(seg);
            }
            out.add(line.toString().stripTrailing());
        }
        return out;
    }

    private static float widthAt(float[] widths, int index) {
        return widths[Math.min(index, widths.length - 1)];
    }

    private static int fitPrefix(PDType0Font font, float size, String seg, float max) {
        int cut = 0;
        int i = 0;
        while (i < seg.length()) {
            int next = i + Character.charCount(seg.codePointAt(i));
            if (width(font, size, seg.substring(0, next).stripTrailing()) > max) break;
            cut = next;
            i = next;
        }
        if (cut == 0) cut = Character.charCount(seg.codePointAt(0));
        while (cut > 1 && cut < seg.length()
                && (isThaiLeadingVowel(seg.charAt(cut - 1)) || isThaiNoBreakBefore(seg.charAt(cut)))) {
            cut--;
        }
        return cut;
    }

    private static boolean isThaiLeadingVowel(char c) {
        return c == 'เ' || c == 'แ' || c == 'โ' || c == 'ใ' || c == 'ไ';
    }

    private static boolean isThaiNoBreakBefore(char c) {
        return Character.getType(c) == Character.NON_SPACING_MARK
                || c == 'ะ' || c == 'า' || c == 'ำ' || c == 'ๆ' || c == 'ฯ';
    }

    private static String withSuffix(PDType0Font font, float size, String line, String suffix, float maxWidth) {
        String base = line == null ? "" : line.stripTrailing();
        while (!base.isEmpty() && width(font, size, base + " " + suffix) > maxWidth) {
            base = base.substring(0, base.offsetByCodePoints(base.length(), -1));
        }
        return base.isEmpty() ? suffix : base + " " + suffix;
    }

    private static String truncate(PDType0Font font, float size, String value, float maxWidth) {
        String base = value;
        while (!base.isEmpty() && width(font, size, base + "…") > maxWidth) {
            base = base.substring(0, base.offsetByCodePoints(base.length(), -1));
        }
        return base + "…";
    }

    private static float width(PDType0Font font, float size, String text) {
        try {
            return font.getStringWidth(safe(font, text)) / 1000f * size;
        } catch (IOException e) {
            return text.length() * size * 0.6f;
        }
    }

    /** ตัดอักขระที่ฟอนต์ไม่รองรับออก เพื่อไม่ให้ showText crash (ตรวจด้วยการ encode จริง) */
    static String safe(PDType0Font font, String value) {
        if (value == null) return "";
        StringBuilder sb = new StringBuilder(value.length());
        int i = 0;
        while (i < value.length()) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\t' || cp == '\n' || cp == '\r') { sb.append(' '); continue; }
            String single = new String(Character.toChars(cp));
            try {
                font.encode(single);   // โยน exception ถ้าฟอนต์ไม่มี glyph นี้
                sb.append(single);
            } catch (Exception ignored) {
                // ข้ามอักขระที่ฟอนต์ไม่รองรับ (กัน crash)
            }
        }
        return sb.toString();
    }

    /* ============================ misc ============================ */
    private InputStream open(String location) throws IOException {
        if (location.startsWith("classpath:")) {
            String path = location.substring("classpath:".length());
            InputStream in = getClass().getClassLoader().getResourceAsStream(path);
            if (in == null) throw new IOException("ไม่พบไฟล์ใน classpath: " + path);
            return in;
        }
        return new FileInputStream(location);
    }

    /** bytes ของแบบฟอร์มเปล่า (cache ครั้งเดียว) */
    private byte[] templateBytes() throws IOException {
        byte[] local = templateCache;
        if (local == null) {
            synchronized (this) {
                local = templateCache;
                if (local == null) {
                    try (InputStream in = open(BLANK_TEMPLATE)) {
                        local = in.readAllBytes();
                    }
                    templateCache = local;
                }
            }
        }
        return local;
    }

    /** bytes ของ resource ที่ไม่เปลี่ยน (cache ต่อ location) */
    private byte[] resourceBytes(String location) {
        return resourceByteCache.computeIfAbsent(location, loc -> {
            try (InputStream in = open(loc)) {
                return in.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private PDType0Font loadFont(PDDocument doc, String primary, List<String> fallbacks) throws IOException {
        List<String> candidates = new ArrayList<>();
        candidates.add(primary);
        candidates.addAll(fallbacks);
        StringBuilder failures = new StringBuilder();
        for (String location : candidates) {
            try {
                log.info("โหลดฟอนต์สำหรับ export PDF: {}", location);
                return PDType0Font.load(doc, new ByteArrayInputStream(resourceBytes(location)));
            } catch (Exception ex) {
                failures.append("\n  - ").append(location).append(" : ").append(ex.getMessage());
            }
        }
        throw new IllegalStateException("ไม่พบ/อ่านไฟล์ฟอนต์ภาษาไทยสำหรับสร้าง PDF ไม่ได้ (ระบุที่ app.export.font) — "
                + "กรุณาวางไฟล์ .ttf (ไม่ใช่ .zip) ไว้ที่ src/main/resources/fonts/ ลองแล้วล้มเหลว:" + failures, null);
    }

    private PDType0Font loadFontOptional(PDDocument doc, String primary, List<String> fallbacks) {
        try {
            return loadFont(doc, primary, fallbacks);
        } catch (Exception ex) {
            log.warn("ไม่พบฟอนต์ตัวหนา ใช้ฟอนต์ปกติแทน: {}", ex.getMessage());
            return null;
        }
    }

    private boolean hasAttachment(List<Attachments> atts, AttachmentCategory category) {
        return atts.stream().anyMatch(a -> a.getCategory() == category);
    }

    private ExecutionResults latestExecution(ChangeRequest cr) {
        return safeList(cr.getExecutionResults()).stream()
                .max(Comparator.comparing(ExecutionResults::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
    }

    private Approvals latestDecision(ChangeRequest cr) {
        return safeList(cr.getApprovals()).stream()
                .filter(a -> a.getDecision() != null)
                .max(Comparator.comparing(Approvals::getDecidedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
    }

    private String recordText(ExecutionResults exec) {
        // "บันทึกผล / ข้อเสนอแนะ" ใช้หมายเหตุจากผลการดำเนินงานเท่านั้น (ไม่ดึง log สถานะซึ่งเป็นข้อความระบบ)
        String notes = exec == null ? "" : blankIfNull(exec.getNotes());
        // Major ที่มีมากกว่า 1 รอบ → แนบ marker ชี้ไปภาคผนวก
        if (exec != null && exec.getRound() != null && exec.getRound() > 1) {
            notes = notes.isEmpty() ? "(ประวัติรอบก่อนหน้า ดูเอกสารแนบ)"
                    : notes + " (ประวัติรอบก่อนหน้า ดูเอกสารแนบ)";
        }
        return notes;
    }

    /** ภาคผนวกประวัติทุกรอบของ Major (เฉพาะเมื่อมากกว่า 1 รอบ) — ใช้ approvals + execution results */
    private void appendMajorRoundHistory(ChangeRequest cr, List<String> appendix) {
        List<Approvals> approvals = new ArrayList<>(safeList(cr.getApprovals()));
        List<ExecutionResults> execs = new ArrayList<>(safeList(cr.getExecutionResults()));
        int maxRound = 0;
        for (Approvals a : approvals) {
            if (a.getRound() != null) maxRound = Math.max(maxRound, a.getRound());
        }
        for (ExecutionResults e : execs) {
            if (e.getRound() != null) maxRound = Math.max(maxRound, e.getRound());
        }
        if (maxRound <= 1) {
            return;
        }
        approvals.sort(Comparator.comparing(a -> a.getRound() == null ? 0 : a.getRound()));
        execs.sort(Comparator.comparing(e -> e.getRound() == null ? 0 : e.getRound()));

        appendix.add("");
        appendix.add("ภาคผนวก: ประวัติการเปลี่ยนแปลงระดับ Major ทุกรอบ");
        for (int r = 1; r <= maxRound; r++) {
            appendix.add("รอบที่ " + r + ":");
            for (Approvals a : approvals) {
                if (a.getRound() != null && a.getRound() == r) {
                    String d = a.getDecision() == ApprovalDecision.APPROVED ? "อนุมัติ" : "ไม่อนุมัติ";
                    String reason = blankIfNull(a.getReason());
                    appendix.add("  - มติ CAB: " + d + (reason.isEmpty() ? "" : " — เหตุผล: " + reason));
                }
            }
            for (ExecutionResults e : execs) {
                if (e.getRound() != null && e.getRound() == r) {
                    boolean ok = Boolean.TRUE.equals(e.getSuccess());
                    StringBuilder sb = new StringBuilder("  - ผลดำเนินงาน: " + (ok ? "สำเร็จ" : "ไม่สำเร็จ"));
                    if (!ok && !blankIfNull(e.getFailureReason()).isEmpty()) {
                        sb.append(" — สาเหตุ: ").append(e.getFailureReason());
                    }
                    if (Boolean.TRUE.equals(e.getRollbackPerformed())) {
                        sb.append(ok ? "" : " (กู้คืนระบบแล้ว)");
                    }
                    appendix.add(sb.toString());
                }
            }
        }
    }

    /** Emergency: ถ้ามีการบันทึกผลกระทบ/แผน "หลัง" เริ่มดำเนินการ → เพิ่มบรรทัดในภาคผนวก */
    private void appendEmergencyBackfill(ChangeRequest cr, List<String> appendix) {
        if (cr.getImplementationStartedAt() == null || emergencyPlanRepository == null) {
            return;
        }
        try {
            var plan = emergencyPlanRepository
                    .findFirstByChangeRequestChangeIdOrderByRoundDesc(cr.getChangeId()).orElse(null);
            if (plan != null && plan.getCreatedAt() != null
                    && plan.getCreatedAt().isAfter(cr.getImplementationStartedAt())) {
                appendix.add("");
                appendix.add("บันทึกผลกระทบ/แผนย้อนหลังเมื่อ " + plan.getCreatedAt()
                        + " (กำหนดไม่เกิน 3 วันทำการ)");
            }
        } catch (Exception ignored) {
            // ภาคผนวกเป็นข้อมูลเสริม — ไม่ให้กระทบการสร้าง PDF หลัก
        }
    }

    private static <T> List<T> safeList(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static String blankIfNull(String value) {
        return value == null ? "" : value.trim();
    }
}
