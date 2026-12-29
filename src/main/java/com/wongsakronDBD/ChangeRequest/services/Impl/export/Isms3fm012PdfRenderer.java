package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.entities.ChangeRequest;
import com.wongsakronDBD.ChangeRequest.domain.entities.StandardChangeRecord;
import com.wongsakronDBD.ChangeRequest.domain.entities.User;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.TestResult;
import com.wongsakronDBD.ChangeRequest.util.ThaiDateFormatter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Renderer ของแบบฟอร์ม ISMS-3FM-012 [Standard Change] 2568-V1.0
 * วางข้อมูลทับบน "ไฟล์ฟอร์มต้นฉบับ" (classpath:templates/export/isms-3fm-012-blank.pdf)
 * reuse ฟอนต์/สี/กลไกลายเซ็นชุดเดียวกับ Isms3fm011PdfRenderer (THSarabunNew + PdfSignatureSupport)
 */
@Component
public class Isms3fm012PdfRenderer {

    private static final Logger log = LoggerFactory.getLogger(Isms3fm012PdfRenderer.class);
    private static final String TEMPLATE = "templates/export/isms-3fm-012-blank.pdf";
    private static final Color INK = new Color(20, 20, 20);
    private static final float BASE = 11f;
    private static final float MIN_FONT = 7.5f;
    /** ระยะเยื้องจากด้านหน้า (ซ้าย) ของเส้นขีด ก่อนวางข้อมูลจากฟอร์ม */
    private static final float X_PAD = 2f;

    private final String regularFontLocation;
    private final String boldFontLocation;

    @Value("${app.upload-dir:uploads/}")
    private String uploadDir = "uploads/";

    public Isms3fm012PdfRenderer(
            @Value("${app.export.font:classpath:fonts/THSarabunNew.ttf}") String regularFontLocation,
            @Value("${app.export.font-bold:classpath:fonts/THSarabunNew-Bold.ttf}") String boldFontLocation) {
        this.regularFontLocation = regularFontLocation;
        this.boldFontLocation = boldFontLocation;
    }

    public byte[] render(ChangeRequest cr, StandardChangeRecord rec) {
        try (PDDocument doc = Loader.loadPDF(templateBytes())) {
            if (doc.getNumberOfPages() == 0) {
                throw new IllegalStateException("ไฟล์ฟอร์ม ISMS-3FM-012 ไม่มีหน้า");
            }
            PDPage page = doc.getPage(0);
            float h = Isms3fm012Layout.PAGE_HEIGHT;

            PDType0Font font = loadFont(doc, regularFontLocation, "classpath:fonts/THSarabunNew.ttf");
            PDType0Font bold = loadFontOptional(doc, boldFontLocation);

            User op = rec != null && rec.getOperator() != null ? rec.getOperator() : cr.getRequester();
            User ack = rec != null ? rec.getAcknowledgedBy() : null;
            boolean hasRollback = rec != null && rec.isHasRollback();

            try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.setNonStrokingColor(INK);

                /* ===== ซ้าย: ข้อมูลหัวเรื่อง ===== */
                put(cs, font, h, Isms3fm012Layout.Left.CHANGE_ID, nz(cr.getChangeCode()));
                put(cs, font, h, Isms3fm012Layout.Left.DATE, thaiDate(rec != null ? rec.getOperatorAt() : null));
                put(cs, font, h, Isms3fm012Layout.Left.INCIDENT, nz(cr.getIncidentId()));
                put(cs, font, h, Isms3fm012Layout.Left.NAME, op != null ? nz(op.getFullName()) : "—");
                put(cs, font, h, Isms3fm012Layout.Left.POSITION, op != null ? nz(op.getPosition()) : "—");
                put(cs, font, h, Isms3fm012Layout.Left.DEPARTMENT, op != null ? nz(op.getDepartment()) : "—");
                put(cs, font, h, Isms3fm012Layout.Left.TOPIC, nz(cr.getChangeDetails()));

                /* ===== ซ้าย: ขั้นตอน/ผล ===== */
                putWrapped(cs, font, h, Isms3fm012Layout.Left.STEPS, rec != null ? rec.getSteps() : null);
                putWrapped(cs, font, h, Isms3fm012Layout.Left.RESULT, rec != null ? rec.getResultDetail() : null);

                /* ===== ซ้าย: ผลการทดสอบ ===== */
                tick(cs, h, Isms3fm012Layout.Left.TEST_PASS, rec != null && rec.getTestResult() == TestResult.PASSED);
                tick(cs, h, Isms3fm012Layout.Left.TEST_FAIL, rec != null && rec.getTestResult() == TestResult.FAILED);
                if (rec != null && rec.getTestResult() == TestResult.FAILED) {
                    put(cs, font, h, Isms3fm012Layout.Left.TEST_FAIL_REASON, nz(rec.getTestFailReason()));
                }
                put(cs, font, h, Isms3fm012Layout.Left.TESTER, rec != null ? nz(rec.getTesterName()) : "—");

                /* ===== ขวา: แผนกู้คืน ===== */
                if (hasRollback) {
                    putWrapped(cs, font, h, Isms3fm012Layout.Right.REASON, rec.getRollbackReason());
                    putWrapped(cs, font, h, Isms3fm012Layout.Right.STEPS, rec.getRollbackSteps());
                    putWrapped(cs, font, h, Isms3fm012Layout.Right.RESULT, rec.getRollbackResult());
                    tick(cs, h, Isms3fm012Layout.Right.TEST_PASS, rec.getRollbackTestResult() == TestResult.PASSED);
                    tick(cs, h, Isms3fm012Layout.Right.TEST_FAIL, rec.getRollbackTestResult() == TestResult.FAILED);
                    if (rec.getRollbackTestResult() == TestResult.FAILED) {
                        put(cs, font, h, Isms3fm012Layout.Right.TEST_FAIL_REASON, nz(rec.getRollbackTestFailReason()));
                    }
                    put(cs, font, h, Isms3fm012Layout.Right.TESTER, nz(rec.getRollbackTester()));
                    fillDate(cs, font, h, Isms3fm012Layout.Right.SIGN_OP_DATE_D,
                            Isms3fm012Layout.Right.SIGN_OP_DATE_M, Isms3fm012Layout.Right.SIGN_OP_DATE_Y,
                            rec.getOperatorAt());
                    fillDate(cs, font, h, Isms3fm012Layout.Right.SIGN_ACK_DATE_D,
                            Isms3fm012Layout.Right.SIGN_ACK_DATE_M, Isms3fm012Layout.Right.SIGN_ACK_DATE_Y,
                            rec.getAcknowledgedAt());
                } else {
                    String msg = "ไม่มีการกู้คืนระบบในรอบนี้ (ระบบดำเนินการเป็นไปตามผลที่คาดหวัง)";
                    putWrappedBox(cs, bold != null ? bold : font, h,
                            Isms3fm012Layout.Right.NOTE_X, Isms3fm012Layout.Right.NOTE_Y,
                            Isms3fm012Layout.Right.NOTE_RIGHT, 13f, msg);
                }

                /* ===== วันที่ลงนาม (ซ้าย) ===== */
                fillDate(cs, font, h, Isms3fm012Layout.Left.SIGN_OP_DATE_D,
                        Isms3fm012Layout.Left.SIGN_OP_DATE_M, Isms3fm012Layout.Left.SIGN_OP_DATE_Y,
                        rec != null ? rec.getOperatorAt() : null);
                fillDate(cs, font, h, Isms3fm012Layout.Left.SIGN_ACK_DATE_D,
                        Isms3fm012Layout.Left.SIGN_ACK_DATE_M, Isms3fm012Layout.Left.SIGN_ACK_DATE_Y,
                        rec != null ? rec.getAcknowledgedAt() : null);
            }

            /* ===== ลายเซ็น 2 ช่อง/คอลัมน์ (รูปกึ่งกลางเหนือเส้น) ===== */
            drawSignature(doc, page, Isms3fm012Layout.Left.SIGN_OP, Isms3fm012Layout.Left.SIGN_OP_NAME,
                    op, h);
            drawSignature(doc, page, Isms3fm012Layout.Left.SIGN_ACK, Isms3fm012Layout.Left.SIGN_ACK_NAME,
                    ack, h);
            if (hasRollback) {
                drawSignature(doc, page, Isms3fm012Layout.Right.SIGN_OP, Isms3fm012Layout.Right.SIGN_OP_NAME,
                        op, h);
                drawSignature(doc, page, Isms3fm012Layout.Right.SIGN_ACK, Isms3fm012Layout.Right.SIGN_ACK_NAME,
                        ack, h);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ PDF ISMS-3FM-012 ไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    /* ========================= drawing ========================= */

    private void drawSignature(PDDocument doc, PDPage page, Isms3fm012Layout.Slot line,
                               Isms3fm012Layout.Slot nameSlot, User user, float h) {
        if (user == null) {
            return;
        }
        float w = line.right() - line.x();
        // วาดรูปลายเซ็นเหนือเส้น (ถ้ามี)
        PdfSignatureSupport.drawSignature(doc, page, line.x(), w, line.y(), h, user, uploadDir, log);
        // พิมพ์ชื่อในวงเล็บ (______) เสมอ — เหมือน ISMS-3FM-011 (มี/ไม่มีรูปลายเซ็น ก็ต้องแสดงชื่อผู้ลงนามกำกับ)
        if (nameSlot != null && user.getFullName() != null && !user.getFullName().isBlank()) {
            try (PDPageContentStream cs = new PDPageContentStream(doc, page,
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.setNonStrokingColor(INK);
                PDType0Font font = loadFont(doc, regularFontLocation, "classpath:fonts/THSarabunNew.ttf");
                putCenteredSlot(cs, font, h, new Isms3fm012Layout.Slot(nameSlot.x(), nameSlot.y(), nameSlot.right()),
                        nz(user.getFullName()));
            } catch (Exception ignored) {
                // เงียบ — ลายเซ็นไม่ใช่ส่วนบังคับ
            }
        }
    }

    private void put(PDPageContentStream cs, PDType0Font font, float h, Isms3fm012Layout.Text t, String value)
            throws IOException {
        if (value == null || value.isBlank()) {
            return;
        }
        float maxW = t.w() > 0 ? t.w() - X_PAD : 10000f;
        float size = fit(font, BASE, value, maxW);
        drawLine(cs, font, size, t.x() + X_PAD, t.y(), value, h);
    }

    private void put(PDPageContentStream cs, PDType0Font font, float h, Isms3fm012Layout.Slot s, String value)
            throws IOException {
        if (value == null || value.isBlank()) {
            return;
        }
        float maxW = s.right() - s.x() - X_PAD;
        float size = fit(font, BASE, value, maxW);
        drawLine(cs, font, size, s.x() + X_PAD, s.y(), value, h);
    }

    private void putCentered(PDPageContentStream cs, PDType0Font font, float h, Isms3fm012Layout.Text t, String value)
            throws IOException {
        if (value == null || value.isBlank()) {
            return;
        }
        float maxW = t.w();
        float size = maxW > 0 ? fit(font, BASE, value, maxW) : BASE;
        float w = width(font, size, value);
        float x = maxW > 0 ? t.x() + (maxW - w) / 2f : t.x();
        drawLine(cs, font, size, x, t.y(), value, h);
    }

    private void putCenteredSlot(PDPageContentStream cs, PDType0Font font, float h, Isms3fm012Layout.Slot s, String value)
            throws IOException {
        if (value == null || value.isBlank()) {
            return;
        }
        float maxW = s.right() - s.x();
        float size = fit(font, BASE, value, maxW);
        float w = width(font, size, value);
        drawLine(cs, font, size, s.x() + (maxW - w) / 2f, s.y(), value, h);
    }

    private void putWrapped(PDPageContentStream cs, PDType0Font font, float h,
                            List<Isms3fm012Layout.Slot> slots, String value) throws IOException {
        if (value == null || value.isBlank() || slots.isEmpty()) {
            return;
        }
        float maxW = slots.get(0).right() - slots.get(0).x() - X_PAD;
        List<String> lines = wrap(font, BASE, value, maxW);
        for (int i = 0; i < slots.size() && i < lines.size(); i++) {
            Isms3fm012Layout.Slot s = slots.get(i);
            drawLine(cs, font, BASE, s.x() + X_PAD, s.y(), lines.get(i), h);
        }
        // ถ้ายังเหลือข้อความเกินจำนวนช่อง → เขียนต่อท้ายช่องสุดท้ายแบบย่อ
        if (lines.size() > slots.size()) {
            Isms3fm012Layout.Slot last = slots.get(slots.size() - 1);
            StringBuilder more = new StringBuilder();
            for (int i = slots.size(); i < lines.size(); i++) more.append(' ').append(lines.get(i));
            String text = truncate(font, BASE, more.toString().trim(), last.right() - last.x() - X_PAD);
            // วาดทับบรรทัดสุดท้าย (ต่อจากบรรทัดเดิม) แบบเลื่อนลงเล็กน้อยไม่ได้ (จำกัดช่อง) → ต่อท้าย
            drawLine(cs, font, BASE - 1.5f, last.x() + X_PAD, last.y() + 1.5f, text, h);
        }
    }

    private void putWrappedBox(PDPageContentStream cs, PDType0Font font, float h,
                               float x, float y, float right, float size, String msg) throws IOException {
        float maxW = right - x;
        List<String> lines = wrap(font, size, msg, maxW);
        float yy = y;
        for (String ln : lines) {
            float w = width(font, size, ln);
            drawLine(cs, font, size, x + (maxW - w) / 2f, yy, ln, h);
            yy += size + 6f;
        }
    }

    private void fillDate(PDPageContentStream cs, PDType0Font font, float h,
                          Isms3fm012Layout.Text d, Isms3fm012Layout.Text m, Isms3fm012Layout.Text y, LocalDateTime dt)
            throws IOException {
        if (dt == null) {
            return;
        }
        putCentered(cs, font, h, d, String.format("%02d", dt.getDayOfMonth()));
        putCentered(cs, font, h, m, String.format("%02d", dt.getMonthValue()));
        putCentered(cs, font, h, y, String.valueOf(dt.getYear() + 543));
    }

    private void tick(PDPageContentStream cs, float h, Isms3fm012Layout.Box box, boolean checked) throws IOException {
        if (!checked) {
            return;
        }
        float x = box.x();
        float yBottom = box.y();
        float s = box.w();
        cs.setStrokingColor(INK);
        cs.setLineWidth(1.5f);
        cs.moveTo(x + 1.4f, yBottom + s * 0.52f);
        cs.lineTo(x + s * 0.42f, yBottom + 1.4f);
        cs.lineTo(x + s - 1.2f, yBottom + s - 1.2f);
        cs.stroke();
    }

    private void drawLine(PDPageContentStream cs, PDType0Font font, float size, float x, float yTop, String value,
                          float h) throws IOException {
        cs.setNonStrokingColor(INK);
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, h - yTop);
        cs.showText(safe(font, value));
        cs.endText();
    }

    /* ========================= text metrics ========================= */

    private float fit(PDType0Font font, float size, String value, float maxW) {
        if (maxW <= 0) {
            return size;
        }
        float w = width(font, size, value);
        if (w <= maxW || w == 0) {
            return size;
        }
        float scaled = size * maxW / w;
        return Math.max(MIN_FONT, scaled);
    }

    private List<String> wrap(PDType0Font font, float size, String value, float maxWidth) throws IOException {
        List<String> out = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return out;
        }
        for (String para : value.split("\n", -1)) {
            StringBuilder cur = new StringBuilder();
            for (String word : para.split(" ")) {
                String test = cur.length() == 0 ? word : cur + " " + word;
                if (width(font, size, test) <= maxWidth) {
                    cur.setLength(0);
                    cur.append(test);
                } else {
                    if (cur.length() > 0) out.add(cur.toString());
                    String rest = word;
                    while (width(font, size, rest) > maxWidth && rest.length() > 1) {
                        int cut = rest.length();
                        while (cut > 1 && width(font, size, rest.substring(0, cut)) > maxWidth) cut--;
                        out.add(rest.substring(0, cut));
                        rest = rest.substring(cut);
                    }
                    cur.setLength(0);
                    cur.append(rest);
                }
            }
            out.add(cur.toString());
        }
        return out;
    }

    private String truncate(PDType0Font font, float size, String value, float maxW) {
        if (maxW <= 0 || width(font, size, value) <= maxW) {
            return value;
        }
        String ell = "…";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            String next = sb + new String(Character.toChars(cp));
            if (width(font, size, next + ell) > maxW) break;
            sb.appendCodePoint(cp);
        }
        return sb + ell;
    }

    private float width(PDType0Font font, float size, String text) {
        try {
            return font.getStringWidth(safe(font, text)) / 1000f * size;
        } catch (IOException ex) {
            return 0f;
        }
    }

    private static String safe(PDType0Font font, String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            try {
                font.getStringWidth(new String(Character.toChars(cp)));
                sb.appendCodePoint(cp);
            } catch (Exception ex) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String thaiDate(LocalDateTime dt) {
        if (dt == null) {
            return "";
        }
        try {
            return ThaiDateFormatter.date(dt);
        } catch (Exception ex) {
            return String.format("%02d/%02d/%d", dt.getDayOfMonth(), dt.getMonthValue(), dt.getYear() + 543);
        }
    }

    /* ========================= template / font ========================= */

    private byte[] templateBytes() throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(TEMPLATE)) {
            if (in == null) {
                throw new IOException("ไม่พบไฟล์ฟอร์มเปล่า " + TEMPLATE);
            }
            return in.readAllBytes();
        }
    }

    private PDType0Font loadFont(PDDocument doc, String primary, String fallback) throws IOException {
        for (String loc : List.of(primary, fallback)) {
            if (loc == null || loc.isBlank()) {
                continue;
            }
            try {
                byte[] bytes = readResourceBytes(loc);
                if (bytes != null) {
                    return PDType0Font.load(doc, new java.io.ByteArrayInputStream(bytes), false);
                }
            } catch (Exception ignored) {
                // ลองตัวถัดไป
            }
        }
        throw new IOException("ไม่พบฟอนต์สำหรับ render PDF: " + primary);
    }

    private PDType0Font loadFontOptional(PDDocument doc, String location) {
        try {
            byte[] bytes = readResourceBytes(location);
            return bytes != null ? PDType0Font.load(doc, new java.io.ByteArrayInputStream(bytes)) : null;
        } catch (Exception ex) {
            log.warn("โหลดฟอนต์ตัวหนาไม่สำเร็จ ใช้ฟอนต์ปกติแทน: {}", ex.getMessage());
            return null;
        }
    }

    private byte[] readResourceBytes(String location) throws IOException {
        if (location.startsWith("classpath:")) {
            try (InputStream in = getClass().getClassLoader()
                    .getResourceAsStream(location.substring("classpath:".length()))) {
                return in != null ? in.readAllBytes() : null;
            }
        }
        java.nio.file.Path p = java.nio.file.Paths.get(location);
        return java.nio.file.Files.exists(p) ? java.nio.file.Files.readAllBytes(p) : null;
    }
}
