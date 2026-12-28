package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.util.Matrix;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.BreakIterator;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * สร้าง "รายงานสรุปการเปลี่ยนแปลงระบบ (Change Request)" สำหรับผู้บริหาร (PDFBox)
 *
 * ลำดับหน้า: ปก → (สารบัญ) → Executive Summary → สัดส่วนตามประเภท (Major/Minor/Standard/Emergency)
 *            → ผู้มีส่วนร่วม → ความเสี่ยง/Rollback → Bottleneck → แนวโน้ม/Heatmap
 *            → รายละเอียดคำร้อง (จัดกลุ่ม ประเภท → ระบบ)
 *
 * ออกแบบ: โทนม่วง/indigo, การ์ดมุมโค้ง + เงา, แถบหัวหน้า, สีประจำประเภทใช้ร่วมกับ Excel (AuditTypeStats)
 * ฟอนต์ไทย THSarabunNew (embed)
 */
@Component
public class AuditReportPdfRenderer {

    private static final Logger log = LoggerFactory.getLogger(AuditReportPdfRenderer.class);

    private static final Locale TH = Locale.forLanguageTag("th-TH");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("d/M/yyyy", TH);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("d/M/yyyy HH:mm", TH);

    // โทนสีระบบ
    private static final Color BRAND = new Color(0x7C, 0x3A, 0xED);
    private static final Color INDIGO = new Color(0x4F, 0x46, 0xE5);
    private static final Color INK = new Color(0x1E, 0x29, 0x3B);
    private static final Color MUTED = new Color(0x64, 0x74, 0x8B);
    private static final Color LIGHT = new Color(0xF1, 0xF5, 0xF9);
    private static final Color BORDER = new Color(0xE2, 0xE8, 0xF0);
    private static final Color SHADOW = new Color(0xE8, 0xEC, 0xF4);
    private static final Color EMERALD = new Color(0x10, 0xB9, 0x81);
    private static final Color AMBER = new Color(0xF5, 0x9E, 0x0B);
    private static final Color ROSE = new Color(0xE1, 0x1D, 0x48);
    private static final Color CYAN = new Color(0x08, 0x91, 0xB2);

    private static final int MAX_TABLE_ROWS = 300;
    private static final float ROW_H = 20f;
    /** ความสูงต่อบรรทัดเมื่อข้อความในแถวตารางรายละเอียดต้องขึ้นบรรทัดใหม่ (ยาวเกินคอลัมน์) */
    private static final float ROW_LINE_H = 14f;
    /** เส้นตายล่างของเนื้อหา (เหนือเส้น footer ที่ y=38) — เนื้อหาต้องไม่ต่ำกว่านี้ */
    private static final float CONTENT_BOTTOM = 48f;

    // ---- Font size scale (สม่ำเสมอทั้งเอกสาร) — ขยายให้ใหญ่ขึ้น (เทียบเท่าเอกสาร spec) ----
    private static final float S_TITLE = 30f;   // ชื่อรายงาน (หน้าปก)
    private static final float S_H1 = 23f;      // ชื่อหน้า
    private static final float S_H2 = 16f;      // หัวข้อ section
    private static final float S_KPI = 28f;     // ตัวเลข KPI
    private static final float S_BODY = 13f;    // เนื้อหา
    private static final float S_SMALL = 10.5f; // ตาราง/footer/meta

    private static final Color CHIP_BG = new Color(0xEE, 0xEA, 0xFE);
    private static final Color WM = new Color(0xEA, 0xED, 0xF6); // สี watermark

    private final String regularFontLocation;
    private final String boldFontLocation;
    // แคช codepoint ที่ฟอนต์รองรับ (ต่อ font) — เลี่ยงการวาดอักษรที่ไม่มี glyph แล้ว stream พัง
    private final Map<PDType0Font, java.util.Set<Integer>> supportedCache = new java.util.WeakHashMap<>();

    public AuditReportPdfRenderer(
            @Value("${app.export.font:classpath:fonts/THSarabunNew.ttf}") String regularFontLocation,
            @Value("${app.export.font-bold:classpath:fonts/THSarabunNew-Bold.ttf}") String boldFontLocation) {
        this.regularFontLocation = regularFontLocation;
        this.boldFontLocation = boldFontLocation;
    }

    public byte[] render(AuditReportModel m) {
        try (PDDocument doc = new PDDocument()) {
            PDType0Font font = loadFont(doc, regularFontLocation, List.of("classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabun.ttf", "classpath:fonts/Sarabun-Regular.ttf"));
            PDType0Font bold = loadFontOptional(doc, boldFontLocation, List.of("classpath:fonts/THSarabunNew-Bold.ttf", "classpath:fonts/Sarabun-Bold.ttf"));
            if (bold == null) {
                log.warn("ไม่พบฟอนต์ตัวหนาสำหรับรายงาน ({} / fallbacks) — ใช้ฟอนต์ปกติแทน ข้อความจะยังแสดงผลได้ระดับปกติ",
                        boldFontLocation);
                bold = font;
            }

            // ---- สถิติแยกตามประเภท (คำนวณจาก rows) + map เลขที่คำขอ → ประเภท (ใช้กับตารางรายละเอียด) ----
            List<AuditExportRow> rows = m.getRows() == null ? List.of() : m.getRows();
            List<AuditTypeStats.TypeStat> types = AuditTypeStats.compute(rows);
            Map<String, String> typeByCode = new HashMap<>();
            for (AuditExportRow r : rows) {
                if (r.getChangeCode() != null) {
                    typeByCode.put(r.getChangeCode(), AuditTypeStats.keyOf(r));
                }
            }
            long typeTotal = types.stream().mapToLong(AuditTypeStats.TypeStat::total).sum();

            coverPage(doc, font, bold, m, types);
            // สร้างหน้าสารบัญไว้ที่ index 1 ตั้งแต่ต้น (แล้วเติมเนื้อหาทีหลัง) — เลี่ยงปัญหา insertBefore/หน้าซ้ำ
            PDPage tocPage = m.isIncludeToc() ? portraitPage(doc) : null;
            int summaryIdx = doc.getNumberOfPages();
            summaryPage(doc, font, bold, m);
            Integer typeIdx = null;
            if (typeTotal > 0) {
                typeIdx = doc.getNumberOfPages();
                typePage(doc, font, bold, types);
            }
            Integer peopleIdx = null;
            boolean hasPeople = (m.isIncludeRequesters() && m.getTopRequesters() != null && !m.getTopRequesters().isEmpty())
                    || (m.isIncludeAssignees() && m.getTopAssignees() != null && !m.getTopAssignees().isEmpty());
            if (hasPeople) {
                peopleIdx = doc.getNumberOfPages();
                peoplePage(doc, font, bold, m);
            }
            Integer riskIdx = null;
            boolean hasRisk = m.getRiskSystems() != null && !m.getRiskSystems().isEmpty();
            boolean hasRollback = m.getRollbackTotal() > 0 && m.getRollbackBySystem() != null && !m.getRollbackBySystem().isEmpty();
            if (hasRisk || hasRollback) {
                riskIdx = doc.getNumberOfPages();
                riskRollbackPage(doc, font, bold, m);
            }
            Integer bottleneckIdx = null;
            if (m.getBottleneck() != null && !m.getBottleneck().isEmpty()) {
                bottleneckIdx = doc.getNumberOfPages();
                bottleneckPage(doc, font, bold, m);
            }
            Integer trendIdx = null;
            if (m.getMonths() != null && m.getMonths().size() >= 2) {
                trendIdx = doc.getNumberOfPages();
                trendPage(doc, font, bold, m);
            }
            int detailIdx = doc.getNumberOfPages();
            detailPages(doc, font, bold, m, types, typeByCode);

            if (tocPage != null) {
                if (doc.getNumberOfPages() > 3) {
                    fillToc(doc, tocPage, font, bold, summaryIdx, typeIdx, peopleIdx, riskIdx, bottleneckIdx, trendIdx, detailIdx);
                } else {
                    doc.getPages().remove(tocPage); // รายงานสั้น — ไม่ต้องมีสารบัญ (กันหน้าเปล่า)
                }
            }
            // เอา watermark ออกตามคำขอ — ไม่วาดข้อความ CONFIDENTIAL ทับหน้าเอกสารอีก
            drawFooters(doc, font, m);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ PDF รายงานไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    /* ============================== PAGES ============================== */

    /** เติมเนื้อหาสารบัญลงในหน้าที่สร้างไว้แล้ว (index 1) — เลขหน้าแสดงตามตำแหน่งจริงหลังมีสารบัญ */
    private void fillToc(PDDocument doc, PDPage toc, PDType0Font font, PDType0Font bold,
                         int summaryIdx, Integer typeIdx, Integer peopleIdx, Integer riskIdx,
                         Integer bottleneckIdx, Integer trendIdx, int detailIdx) throws IOException {
        PDRectangle box = toc.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, toc, PDPageContentStream.AppendMode.APPEND, true, true)) {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "สารบัญ (Table of Contents)");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 34;

            List<String[]> entries = new ArrayList<>();
            entries.add(new String[]{"บทสรุปผู้บริหาร (Executive Summary)", String.valueOf(summaryIdx + 1)});
            if (typeIdx != null) {
                entries.add(new String[]{"สัดส่วนตามประเภทการเปลี่ยนแปลง (Major / Minor / Standard / Emergency)", String.valueOf(typeIdx + 1)});
            }
            if (peopleIdx != null) {
                entries.add(new String[]{"ผู้มีส่วนร่วมมากที่สุด (Requesters / Assignees)", String.valueOf(peopleIdx + 1)});
            }
            if (riskIdx != null) {
                entries.add(new String[]{"ความเสี่ยง & การกู้คืนระบบ (Risk & Rollback)", String.valueOf(riskIdx + 1)});
            }
            if (bottleneckIdx != null) {
                entries.add(new String[]{"คอขวดของกระบวนการ (Bottleneck)", String.valueOf(bottleneckIdx + 1)});
            }
            if (trendIdx != null) {
                entries.add(new String[]{"แนวโน้ม & ความถี่รายวัน", String.valueOf(trendIdx + 1)});
            }
            entries.add(new String[]{"รายละเอียดคำร้องทั้งหมด (จัดกลุ่มตามประเภทและระบบ)", String.valueOf(detailIdx + 1)});

            for (String[] e : entries) {
                show(cs, font, S_BODY, INK, margin, y, e[0]);
                float tw = textWidth(font, S_BODY, e[0]);
                show(cs, font, S_BODY, MUTED, margin + tw + 6, y, "..................................................");
                show(cs, bold, S_BODY, INDIGO, w - margin - textWidth(bold, S_BODY, e[1]) - 4, y, e[1]);
                y -= 30;
            }
        }
    }

    private void coverPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m,
                           List<AuditTypeStats.TypeStat> types) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float h = box.getHeight();
        float margin = 56;

        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            // พื้นหลังส่วนหัว (แบรนด์) + แถบไล่โทน
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(0, h - 210, w, 210);
            cs.fill();
            cs.setNonStrokingColor(new Color(0x5B, 0x4F, 0xE9));
            cs.addRect(0, h - 210, w, 70);
            cs.fill();
            cs.setNonStrokingColor(BRAND);
            cs.addRect(0, h - 218, w, 8);
            cs.fill();
            // วงกลมตกแต่งจาง ๆ มุมขวาบน
            fillCircle(cs, w - 40, h - 40, 120, new Color(0x63, 0x59, 0xEC));
            fillCircle(cs, w - 10, h - 150, 60, new Color(0x6D, 0x4B, 0xEF));

            // โลโก้ (ถ้ามี) + ชื่อระบบ
            if (!drawLogo(doc, cs, m, margin, h - 96, 40)) {
                fillRound(cs, margin, h - 96, 40, 40, 9, Color.WHITE);
                show(cs, bold, 20, INDIGO, margin + 11, h - 82, "CR");
            }
            show(cs, bold, 16, Color.WHITE, margin + 54, h - 74, "Digital Change Request");
            show(cs, font, 11, new Color(0xDD, 0xD8, 0xFE), margin + 54, h - 92, "ระบบบริหารจัดการคำร้องเปลี่ยนแปลง (ISMS)");

            show(cs, bold, 12, new Color(0xC7, 0xD2, 0xFE), margin, h - 150, "EXECUTIVE REPORT · รายงานสำหรับผู้บริหาร");

            // ชื่อรายงาน
            show(cs, bold, 32, INK, margin, h - 280, "รายงานสรุปการเปลี่ยนแปลงระบบ");
            show(cs, font, 17, MUTED, margin, h - 314, "(Change Request)");

            // กล่องข้อมูล (ตัวกรอง) — สูงตามจำนวนบรรทัดจริง
            String filterText = safe(m.getFilterLabel()).trim();
            if (filterText.isEmpty() || filterText.equals("ทั้งหมด")) {
                filterText = "ไม่ได้กรอง — แสดงข้อมูลทั้งหมด";
            }
            String rangeText = safe(m.getRangeLabel()).trim();
            if (rangeText.isEmpty()) {
                rangeText = "ทั้งหมด";
            }
            // คอลัมน์ค่า (label: value) เริ่มที่ margin+170 ส่วนกล่องกว้าง w-margin*2 มี padding ขวา 16
            // จึงต้องคำนวณความกว้างที่เหลือจริงให้ wrap/ตัดคำ ไม่ให้ข้อความไหลเกินขอบกล่อง/ขอบกระดาษ
            float infoValueX = margin + 170;
            float infoValueMaxW = (margin + (w - margin * 2)) - 16 - infoValueX;
            List<String> filterLines = wrap(font, 13, filterText, infoValueMaxW);
            float boxH = 98 + filterLines.size() * 18;
            float boxY = h - 360 - boxH;
            roundedBox(cs, margin, boxY, w - margin * 2, boxH, 10, new Color(0xF7, 0xF8, 0xFE), BORDER);

            float ty = h - 386;
            show(cs, bold, 13, INDIGO, margin + 16, ty, "ช่วงเวลาที่ครอบคลุม");
            show(cs, font, 13, INK, infoValueX, ty, truncate(font, 13, rangeText, infoValueMaxW));
            ty -= 23;
            show(cs, bold, 13, INDIGO, margin + 16, ty, "วันที่ออกรายงาน");
            show(cs, font, 13, INK, infoValueX, ty,
                    truncate(font, 13, m.getGeneratedAt() == null ? "-" : m.getGeneratedAt().format(DT) + " น.", infoValueMaxW));
            ty -= 23;
            show(cs, bold, 13, INDIGO, margin + 16, ty, "ตัวกรองที่ใช้");
            float fy = ty;
            for (String ln : filterLines) {
                show(cs, font, 13, MUTED, infoValueX, fy, ln);
                fy -= 18;
            }

            // ชิปสรุปตามประเภท (Major / Minor / Standard / Emergency)
            if (types != null && !types.isEmpty()) {
                float chipTop = boxY - 30;
                show(cs, bold, 12, INDIGO, margin, chipTop + 8, "สัดส่วนตามประเภทการเปลี่ยนแปลง");
                int n = Math.min(4, types.size());
                float gap = 10;
                float cwid = (w - margin * 2 - gap * (n - 1)) / n;
                for (int i = 0; i < n; i++) {
                    AuditTypeStats.TypeStat t = types.get(i);
                    Color tc = new Color(t.rgb());
                    float cx = margin + i * (cwid + gap);
                    fillRound(cs, cx, chipTop - 56, cwid, 50, 8, blend(tc, 0.12f));
                    fillRound(cs, cx, chipTop - 56, 4, 50, 2, tc);
                    show(cs, bold, 12, tc, cx + 14, chipTop - 22, t.label());
                    String num = String.valueOf(t.total());
                    show(cs, bold, 18, INK, cx + 14, chipTop - 44, num);
                    show(cs, font, S_SMALL, MUTED, cx + 14 + textWidth(bold, 18, num) + 6, chipTop - 44,
                            "รายการ · " + t.sharePct() + "%");
                }
            }

            // แถบล่าง + หมายเหตุ
            cs.setNonStrokingColor(BRAND);
            cs.addRect(margin, 80, w - margin * 2, 3);
            cs.fill();
            show(cs, font, 11, MUTED, margin, 60, "จัดทำโดยระบบ Digital Change Request — ใช้ประกอบการประชุม/ตัดสินใจ");
            // QR (ถ้ามี public URL) มุมขวาล่าง
            drawQr(cs, font, m, w - margin - 72, 92, 72);
        }
    }

    /** วาดโลโก้จากไฟล์ (PNG) — คืน true ถ้าวาดสำเร็จ */
    private boolean drawLogo(PDDocument doc, PDPageContentStream cs, AuditReportModel m, float x, float y, float size) {
        if (!m.isIncludeLogo() || m.getLogoPath() == null || m.getLogoPath().isBlank()) {
            return false;
        }
        try {
            PDImageXObject img = PDImageXObject.createFromFile(m.getLogoPath(), doc);
            cs.drawImage(img, x, y, size, size);
            return true;
        } catch (Exception ex) {
            log.warn("โหลดโลโก้ไม่สำเร็จ ({}): {}", m.getLogoPath(), ex.getMessage());
            return false;
        }
    }

    /** วาด QR code จาก reportUrl (ถ้ามี) */
    private void drawQr(PDPageContentStream cs, PDType0Font font, AuditReportModel m, float x, float y, float size) throws IOException {
        if (!m.isIncludeQr() || m.getReportUrl() == null || m.getReportUrl().isBlank()) {
            return;
        }
        try {
            int px = 160;
            BitMatrix bm = new QRCodeWriter().encode(m.getReportUrl(), BarcodeFormat.QR_CODE, px, px);
            cs.setNonStrokingColor(INK);
            float cell = size / bm.getWidth();
            for (int r = 0; r < bm.getHeight(); r++) {
                for (int c = 0; c < bm.getWidth(); c++) {
                    if (bm.get(c, r)) {
                        cs.addRect(x + c * cell, y + (bm.getHeight() - 1 - r) * cell, cell, cell);
                    }
                }
            }
            cs.fill();
            show(cs, font, S_SMALL, MUTED, x - 6, y - 12, "สแกนดูรายงานย้อนหลัง");
        } catch (Exception ex) {
            log.warn("สร้าง QR ไม่สำเร็จ: {}", ex.getMessage());
        }
    }

    private void summaryPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float bottom = 64; // กันชน footer
        float y = box.getHeight() - 70;

        PDPageContentStream cs = new PDPageContentStream(doc, page);
        try {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "บทสรุปผู้บริหาร (Executive Summary)");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 30;

            // Executive narrative (bullet)
            if (m.getNarrative() != null && !m.getNarrative().isEmpty()) {
                float nTop = y + 14;
                float nh = 22;
                for (String line : m.getNarrative()) {
                    nh += wrap(font, S_BODY, "- " + line, w - margin * 2 - 28).size() * 16;
                }
                fillRound(cs, margin, nTop - nh - 4, w - margin * 2, nh + 10, 8, new Color(0xF7, 0xF8, 0xFE));
                strokeRound(cs, margin, nTop - nh - 4, w - margin * 2, nh + 10, 8, BORDER, 0.8f);
                show(cs, bold, S_BODY, INDIGO, margin + 14, y, "สรุปผู้บริหารโดยย่อ");
                y -= 18;
                for (String line : m.getNarrative()) {
                    for (String wl : wrap(font, S_BODY, "- " + line, w - margin * 2 - 28)) {
                        show(cs, font, S_BODY, INK, margin + 14, y, wl);
                        y -= 16;
                    }
                }
                y -= 26;
            }

            // KPI cards (2 x 3)
            AuditSummaryDtoView v = view(m);
            float gap = 14;
            float cw = (w - margin * 2 - gap) / 2f;
            float ch = 66;
            Integer trendPct = trendOf(v.total, m.getSummary() == null ? 0 : m.getSummary().getPrevTotal());
            Integer tClosed = trendOf(v.closedSuccess, m.getPrevClosedSuccess());
            Integer tInProg = trendOf(v.inProgress, m.getPrevInProgress());
            Integer tFailed = trendOf(v.failed, m.getPrevFailed());
            kpi(cs, font, bold, margin, y, cw, ch, "จำนวน CR ทั้งหมด", v.total, BRAND, trendPct);
            kpi(cs, font, bold, margin + cw + gap, y, cw, ch, "ปิดสำเร็จ", v.closedSuccess, EMERALD, tClosed);
            y -= ch + gap;
            kpi(cs, font, bold, margin, y, cw, ch, "กำลังดำเนินการ", v.inProgress, AMBER, tInProg);
            kpi(cs, font, bold, margin + cw + gap, y, cw, ch, "ยุติ / ไม่อนุมัติ / ยกเลิก", v.failed, ROSE, tFailed);
            y -= ch + gap;
            kpi(cs, font, bold, margin, y, cw, ch, "อัตราความสำเร็จ", m.getSuccessRatePct(), INDIGO, "%");
            kpi(cs, font, bold, margin + cw + gap, y, cw, ch, "ระยะเวลาเฉลี่ยปิด CR (วัน)",
                    formatDays(m.getAvgClosureDays()), CYAN);
            y -= ch + gap;
            if (m.getSlaEvaluated() > 0) {
                int slaPct = (int) Math.round(m.getSlaOnTime() * 100.0 / m.getSlaEvaluated());
                kpi(cs, font, bold, margin, y, cw, ch, "ปิดภายใน SLA (%)", slaPct, EMERALD, "%");
                kpi(cs, font, bold, margin + cw + gap, y, cw, ch, "เกิน SLA (รายการ)", m.getSlaOverdue(), ROSE);
                y -= ch + gap;
            }
            y -= 14;

            // trend line (wrap + dynamic height) — เช็คพื้นที่ก่อนวาด ไม่ให้ก้อนข้อความเกิน footer
            if (m.getSummary() != null && m.getSummary().getPrevFrom() != null) {
                String t = "แนวโน้มเทียบช่วงก่อนหน้า (" + m.getSummary().getPrevFrom().format(D) + " – " + m.getSummary().getPrevTo().format(D) + "): "
                        + m.getSummary().getPrevTotal() + " รายการ" + delta(m.getSummary().getTotal(), m.getSummary().getPrevTotal());
                List<String> lines = wrap(font, 12, t, w - margin * 2);
                float neededTrend = lines.size() * 18 + 9;
                if (y - neededTrend < bottom) {
                    cs.close();
                    page = portraitPage(doc);
                    box = page.getMediaBox();
                    cs = new PDPageContentStream(doc, page);
                    topStrip(cs, box);
                    y = box.getHeight() - 70;
                }
                for (String ln : lines) {
                    show(cs, font, 12, MUTED, margin, y, ln);
                    y -= 18;
                }
                y -= 8;
            }

            // status distribution (donut) + legend — ทั้งหัวข้อและกราฟต้องอยู่หน้าเดียวกัน ย้ายทั้งก้อนถ้าไม่พอ
            float neededDonut = 26 + 176;
            if (y - neededDonut < bottom) {
                cs.close();
                page = portraitPage(doc);
                box = page.getMediaBox();
                cs = new PDPageContentStream(doc, page);
                topStrip(cs, box);
                y = box.getHeight() - 70;
            }
            sectionTitle(cs, bold, margin, y, w - margin * 2, "สัดส่วนตามสถานะ");
            y -= 30;
            donutChart(cs, font, bold, margin, y, w - margin * 2, v);
            y -= 176;

            // cross-tab: urgency x impact — ย้ายทั้งก้อน (หัวข้อ+หัวตาราง+2 แถว) ถ้าพื้นที่ไม่พอ
            float neededCross = 26 + 22 * 3;
            if (y - neededCross < bottom) {
                cs.close();
                page = portraitPage(doc);
                box = page.getMediaBox();
                cs = new PDPageContentStream(doc, page);
                topStrip(cs, box);
                y = box.getHeight() - 70;
            }
            sectionTitle(cs, bold, margin, y, w - margin * 2, "สรุปตามความเร่งด่วน × ระดับผลกระทบ");
            y -= 30;
            y = urgencyImpactTable(cs, font, bold, margin, y, m);

            // top systems (dynamic: ขึ้นหน้าใหม่ถ้าที่ไม่พอ)
            float barsNeeded = 30 + Math.min(5, Math.max(1, m.getTopSystems() == null ? 0 : m.getTopSystems().size())) * 24f + 10;
            if (y - barsNeeded < bottom) {
                cs.close();
                page = portraitPage(doc);
                box = page.getMediaBox();
                cs = new PDPageContentStream(doc, page);
                topStrip(cs, box);
                y = box.getHeight() - 70;
            }
            sectionTitle(cs, bold, margin, y, w - margin * 2, "ระบบที่มีการเปลี่ยนแปลงมากที่สุด (Top 5)");
            y -= 30;
            horizontalBars(cs, font, bold, margin, y, w - margin * 2, m.getTopSystems(), 5);
        } finally {
            cs.close();
        }
    }

    /* ============================== หน้าแยกตามประเภท ============================== */

    private void typePage(PDDocument doc, PDType0Font font, PDType0Font bold,
                          List<AuditTypeStats.TypeStat> types) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float bottom = 64;
        float y = box.getHeight() - 70;

        PDPageContentStream cs = new PDPageContentStream(doc, page);
        try {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "สัดส่วนตามประเภทการเปลี่ยนแปลง");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 24;

            // ข้อสังเกตสั้น ๆ
            for (String s : typeInsights(types)) {
                for (String wl : wrap(font, S_BODY, "- " + s, w - margin * 2)) {
                    show(cs, font, S_BODY, INK, margin, y, wl);
                    y -= 16;
                }
            }
            y -= 14;

            sectionTitle(cs, bold, margin, y, w - margin * 2, "สัดส่วนจำนวน CR แยกตามประเภท");
            y -= 30;
            y = stackedShareBar(cs, font, bold, margin, y, w - margin * 2, types);
            y -= 16;

            sectionTitle(cs, bold, margin, y, w - margin * 2, "สรุปรายประเภท");
            y -= 30;
            float gap = 14;
            float cw = (w - margin * 2 - gap) / 2f;
            float chh = 160;
            for (int i = 0; i < types.size(); i += 2) {
                if (y - chh < bottom) {
                    cs.close();
                    page = portraitPage(doc);
                    box = page.getMediaBox();
                    cs = new PDPageContentStream(doc, page);
                    topStrip(cs, box);
                    y = box.getHeight() - 70;
                }
                typeCard(cs, font, bold, margin, y, cw, chh, types.get(i));
                if (i + 1 < types.size()) {
                    typeCard(cs, font, bold, margin + cw + gap, y, cw, chh, types.get(i + 1));
                }
                y -= chh + gap;
            }

            float need = 30 + 20 + (types.size() + 1) * 20 + 30;
            if (y - need < bottom) {
                cs.close();
                page = portraitPage(doc);
                box = page.getMediaBox();
                cs = new PDPageContentStream(doc, page);
                topStrip(cs, box);
                y = box.getHeight() - 70;
            }
            sectionTitle(cs, bold, margin, y, w - margin * 2, "ตารางเปรียบเทียบระหว่างประเภท");
            y -= 30;
            y = typeTable(cs, font, bold, margin, y, types);
            show(cs, font, S_SMALL, MUTED, margin, y - 6,
                    "* ยุติ/ยกเลิก รวมคำร้องที่ไม่อนุมัติ  ·  อัตราสำเร็จ = ปิดสำเร็จ ÷ (ปิดสำเร็จ + ยุติ/ยกเลิก)  ·  เฉลี่ย คิดจากรายการที่ปิดแล้ว");
        } finally {
            cs.close();
        }
    }

    private List<String> typeInsights(List<AuditTypeStats.TypeStat> types) {
        List<String> out = new ArrayList<>();
        long all = types.stream().mapToLong(AuditTypeStats.TypeStat::total).sum();
        if (all <= 0) {
            out.add("ไม่พบคำร้องตามตัวกรอง จึงไม่มีข้อมูลแยกตามประเภท");
            return out;
        }
        AuditTypeStats.TypeStat top = null;
        AuditTypeStats.TypeStat fast = null;
        AuditTypeStats.TypeStat slow = null;
        AuditTypeStats.TypeStat risk = null;
        for (AuditTypeStats.TypeStat t : types) {
            if (top == null || t.total() > top.total()) {
                top = t;
            }
            if (t.avgClosureDays() >= 0) {
                if (fast == null || t.avgClosureDays() < fast.avgClosureDays()) {
                    fast = t;
                }
                if (slow == null || t.avgClosureDays() > slow.avgClosureDays()) {
                    slow = t;
                }
            }
            if (t.failed() > 0 && (risk == null || t.failed() > risk.failed())) {
                risk = t;
            }
        }
        out.add("ประเภทที่มีการยื่นมากที่สุด: " + top.label() + " " + top.total() + " รายการ (" + top.sharePct() + "% ของทั้งหมด)");
        if (fast != null && slow != null) {
            if (fast == slow) {
                out.add("ระยะเวลาปิดเฉลี่ยของ " + fast.label() + ": " + formatDays(fast.avgClosureDays()) + " วัน");
            } else {
                out.add("ปิดเร็วที่สุด: " + fast.label() + " (เฉลี่ย " + formatDays(fast.avgClosureDays())
                        + " วัน)  ·  ช้าที่สุด: " + slow.label() + " (เฉลี่ย " + formatDays(slow.avgClosureDays()) + " วัน)");
            }
        }
        if (risk != null) {
            out.add("ประเภทที่ยุติ/ไม่อนุมัติ/ยกเลิกมากที่สุด: " + risk.label() + " " + risk.failed() + " รายการ");
        }
        return out;
    }

    /** แถบสัดส่วน 100% แยกตามประเภท + legend — คืน y ถัดจาก legend */
    private float stackedShareBar(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w,
                                  List<AuditTypeStats.TypeStat> types) throws IOException {
        long total = types.stream().mapToLong(AuditTypeStats.TypeStat::total).sum();
        float h = 26;
        if (total <= 0) {
            fillRound(cs, x, y - h, w, h, 6, LIGHT);
            show(cs, font, S_BODY, MUTED, x + 12, y - 18, "ไม่มีข้อมูล");
            return y - h - 12;
        }
        float cx = x;
        for (AuditTypeStats.TypeStat t : types) {
            if (t.total() <= 0) {
                continue;
            }
            float sw = w * t.total() / total;
            cs.setNonStrokingColor(new Color(t.rgb()));
            cs.addRect(cx, y - h, Math.max(1f, sw - 1.5f), h);
            cs.fill();
            String lbl = t.sharePct() + "%";
            if (sw > 44) {
                show(cs, bold, S_BODY, Color.WHITE, cx + sw / 2 - textWidth(bold, S_BODY, lbl) / 2, y - 18, lbl);
            }
            cx += sw;
        }
        float lx = x;
        float ly = y - h - 20;
        for (AuditTypeStats.TypeStat t : types) {
            String txt = t.label() + "  " + t.total() + " (" + t.sharePct() + "%)";
            float tw = textWidth(font, S_BODY, txt);
            if (lx + 16 + tw > x + w) {
                lx = x;
                ly -= 18;
            }
            fillCircle(cs, lx + 4, ly + 3, 4, new Color(t.rgb()));
            show(cs, font, S_BODY, INK, lx + 14, ly - 1, txt);
            lx += 14 + tw + 18;
        }
        return ly - 10;
    }

    /** การ์ดสรุปของแต่ละประเภท — y = ขอบบนของการ์ด */
    private void typeCard(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                          AuditTypeStats.TypeStat t) throws IOException {
        Color tc = new Color(t.rgb());
        fillRound(cs, x + 1.5f, y - h - 1.5f, w, h, 8, SHADOW);
        fillRound(cs, x, y - h, w, h, 8, Color.WHITE);
        strokeRound(cs, x, y - h, w, h, 8, BORDER, 0.8f);
        fillRound(cs, x + 10, y - h + 12, 4, h - 24, 2, tc);

        float cx = x + 24;
        float inner = w - 40;
        show(cs, bold, 16, tc, cx, y - 26, t.label());

        String share = t.sharePct() + "%";
        float sw = textWidth(bold, S_BODY, share) + 16;
        fillRound(cs, x + w - sw - 12, y - 30, sw, 18, 8, blend(tc, 0.15f));
        show(cs, bold, S_BODY, tc, x + w - sw - 5, y - 26, share);

        show(cs, font, S_SMALL, MUTED, cx, y - 40, truncate(font, S_SMALL, t.description(), inner));

        String tot = String.valueOf(t.total());
        show(cs, bold, 30, INK, cx, y - 76, tot);
        float tw = textWidth(bold, 30, tot);
        show(cs, font, S_BODY, MUTED, cx + tw + 6, y - 76, "รายการ");
        if (t.urgent() > 0) {
            String u = "เร่งด่วน " + t.urgent();
            show(cs, font, S_SMALL, ROSE, x + w - 14 - textWidth(font, S_SMALL, u), y - 76, u);
        }

        float colW = inner / 3f;
        String[] lb = {"ปิดสำเร็จ", "กำลังดำเนินการ", "ยุติ/ยกเลิก"};
        long[] vv = {t.closedSuccess(), t.inProgress(), t.failed()};
        Color[] cc = {EMERALD, AMBER, ROSE};
        for (int i = 0; i < 3; i++) {
            show(cs, font, S_SMALL, MUTED, cx + i * colW, y - 98, lb[i]);
            show(cs, bold, 14, cc[i], cx + i * colW, y - 114, String.valueOf(vv[i]));
        }

        fillRound(cs, cx, y - 130, inner, 6, 3, LIGHT);
        if (t.successRatePct() > 0) {
            fillRound(cs, cx, y - 130, Math.max(6f, inner * t.successRatePct() / 100f), 6, 3, tc);
        }
        String cap = t.successRatePct() < 0 ? "ยังไม่มีรายการที่จบ" : "อัตราปิดสำเร็จ " + t.successRatePct() + "%";
        if (t.avgClosureDays() >= 0) {
            cap += "  ·  เฉลี่ยปิด " + formatDays(t.avgClosureDays()) + " วัน";
        }
        show(cs, font, S_SMALL, MUTED, cx, y - 146, cap);
    }

    /** ตารางเปรียบเทียบประเภท — คืน y ของแถวล่างสุด */
    private float typeTable(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y,
                            List<AuditTypeStats.TypeStat> types) throws IOException {
        float[] cols = {92, 46, 52, 60, 58, 34, 46, 48, 47};
        String[] heads = {"ประเภท", "ทั้งหมด", "ปิดสำเร็จ", "กำลังดำเนินการ", "ยุติ/ยกเลิก*", "ร่าง", "เร่งด่วน", "อัตราสำเร็จ", "เฉลี่ย (วัน)"};
        float rowH = 22;
        float tw = totalWidth(cols);

        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, tw, rowH);
        cs.fill();
        float cx = x + 6;
        for (int i = 0; i < heads.length; i++) {
            show(cs, bold, S_SMALL, Color.WHITE, cx, y + 2, truncate(bold, S_SMALL, heads[i], cols[i] - 8));
            cx += cols[i];
        }
        y -= rowH;

        long sT = 0, sOk = 0, sP = 0, sF = 0, sD = 0, sU = 0, sC = 0;
        double sDays = 0;
        boolean alt = false;
        for (AuditTypeStats.TypeStat t : types) {
            if (alt) {
                cs.setNonStrokingColor(new Color(0xFA, 0xFB, 0xFD));
                cs.addRect(x, y - 4, tw, rowH);
                cs.fill();
            }
            Color tc = new Color(t.rgb());
            fillCircle(cs, x + 11, y + 5, 3.5f, tc);
            show(cs, bold, S_SMALL, tc, x + 20, y + 2, t.label());
            String[] vals = {
                    String.valueOf(t.total()), String.valueOf(t.closedSuccess()), String.valueOf(t.inProgress()),
                    String.valueOf(t.failed()), String.valueOf(t.draft()), String.valueOf(t.urgent()),
                    t.successRatePct() < 0 ? "-" : t.successRatePct() + "%",
                    t.avgClosureDays() < 0 ? "-" : formatDays(t.avgClosureDays())};
            cx = x + 6 + cols[0];
            for (int i = 0; i < vals.length; i++) {
                show(cs, font, S_SMALL, INK, cx, y + 2, vals[i]);
                cx += cols[i + 1];
            }
            line(cs, x, y - 4, x + tw, y - 4, BORDER);
            sT += t.total();
            sOk += t.closedSuccess();
            sP += t.inProgress();
            sF += t.failed();
            sD += t.draft();
            sU += t.urgent();
            sC += t.closedCount();
            if (t.avgClosureDays() >= 0) {
                sDays += t.avgClosureDays() * t.closedCount();
            }
            y -= rowH;
            alt = !alt;
        }

        // แถวรวม
        cs.setNonStrokingColor(LIGHT);
        cs.addRect(x, y - 4, tw, rowH);
        cs.fill();
        show(cs, bold, S_SMALL, INDIGO, x + 20, y + 2, "รวม");
        String[] tv = {
                String.valueOf(sT), String.valueOf(sOk), String.valueOf(sP), String.valueOf(sF),
                String.valueOf(sD), String.valueOf(sU),
                (sOk + sF) == 0 ? "-" : Math.round(sOk * 100.0 / (sOk + sF)) + "%",
                sC == 0 ? "-" : formatDays(sDays / sC)};
        cx = x + 6 + cols[0];
        for (int i = 0; i < tv.length; i++) {
            show(cs, bold, S_SMALL, INDIGO, cx, y + 2, tv[i]);
            cx += cols[i + 1];
        }
        line(cs, x, y - 4, x + tw, y - 4, INDIGO);
        y -= rowH;
        return y;
    }

    /* ============================== แนวโน้ม / ผู้มีส่วนร่วม ============================== */

    private void trendPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;

        List<AuditReportModel.MonthBucket> buckets = m.getMonths();
        List<AuditReportModel.MonthBucket> prevBuckets = m.getPrevMonths();
        boolean quarterly = buckets != null && buckets.size() > 12;
        if (quarterly) {
            buckets = aggregateQuarters(buckets);
            if (prevBuckets != null && !prevBuckets.isEmpty()) {
                prevBuckets = aggregateQuarters(prevBuckets);
            }
        }

        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, quarterly ? "แนวโน้มจำนวน CR ต่อไตรมาส" : "แนวโน้มจำนวน CR ต่อเดือน");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 30;
            if (m.isIncludePrevCompare() && prevBuckets != null && !prevBuckets.isEmpty()) {
                groupedBars(cs, font, bold, margin, 140, w - margin * 2, y - 140, buckets, prevBuckets);
            } else {
                verticalBars(cs, font, bold, margin, 120, w - margin * 2, y - 120, buckets);
            }
        }

        // Heatmap อยู่หน้าใหม่ (ถ้ามีข้อมูล + เปิดใช้)
        if (m.isIncludeHeatmap() && m.getHeatmap() != null && !m.getHeatmap().isEmpty()) {
            PDPage hp = portraitPage(doc);
            PDRectangle hb = hp.getMediaBox();
            float hw = hb.getWidth();
            float hy = hb.getHeight() - 70;
            try (PDPageContentStream cs = new PDPageContentStream(doc, hp)) {
                topStrip(cs, hb);
                show(cs, bold, S_H1, INDIGO, margin, hy, "ความถี่การยื่นคำขอรายวัน (Heatmap)");
                hy -= 14;
                line(cs, margin, hy, hw - margin, hy, BORDER);
                hy -= 30;
                heatmapGrid(cs, font, bold, margin, hy, hw - margin * 2, m.getHeatmap());
            }
        }
    }

    /** กราฟแท่งคู่ — เทียบ "ปีที่เลือก" (INDIGO) กับ "ปีก่อนหน้า" (CYAN) จับคู่ทีละเดือน (หรือไตรมาส) */
    private void groupedBars(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float bottom, float w, float height,
                             List<AuditReportModel.MonthBucket> cur, List<AuditReportModel.MonthBucket> prev) throws IOException {
        long[] curV = new long[13];
        long[] prevV = new long[13];
        boolean quarterly = false;
        String curYear = null, prevYear = null;
        for (AuditReportModel.MonthBucket b : cur) {
            String[] p = period(b.getLabel());
            if (p == null) {
                continue;
            }
            if ("Q".equals(p[2])) quarterly = true;
            try { curV[Integer.parseInt(p[0])] += b.getCount(); } catch (Exception ignored) { }
            if (curYear == null) curYear = p[1];
        }
        for (AuditReportModel.MonthBucket b : prev) {
            String[] p = period(b.getLabel());
            if (p == null) {
                continue;
            }
            if ("Q".equals(p[2])) quarterly = true;
            try { prevV[Integer.parseInt(p[0])] += b.getCount(); } catch (Exception ignored) { }
            if (prevYear == null) prevYear = p[1];
        }
        int slots = quarterly ? 4 : 12;
        long max = 1;
        for (int i = 1; i <= slots; i++) {
            max = Math.max(max, Math.max(curV[i], prevV[i]));
        }
        float slot = w / slots;
        float barW = Math.min(20, slot * 0.32f);
        float usable = height - 14;   // เผื่อที่ด้านบนให้ป้ายตัวเลข ไม่ให้แท่งชนขอบ
        cs.setNonStrokingColor(BORDER);
        cs.addRect(x, bottom, w, 0.8f);
        cs.fill();

        for (int m = 1; m <= slots; m++) {
            int i = m - 1;
            float cH = usable * curV[m] / max;
            float pH = usable * prevV[m] / max;
            float cxx = x + i * slot + slot / 2 - barW - 1;
            float pxx = x + i * slot + slot / 2 + 1;
            cs.setNonStrokingColor(CYAN);
            cs.addRect(pxx, bottom, barW, pH);
            cs.fill();
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(cxx, bottom, barW, cH);
            cs.fill();

            // ป้ายตัวเลขเหนือแท่งเสมอ (ปีที่เลือก INDIGO / ปีก่อนหน้า CYAN) — ไม่ให้ชนขอบบน
            if (curV[m] > 0) {
                String cv = String.valueOf(curV[m]);
                show(cs, bold, 8, INDIGO, cxx + barW / 2 - textWidth(bold, 8, cv) / 2, bottom + cH + 4, cv);
            }
            if (prevV[m] > 0) {
                String pv = String.valueOf(prevV[m]);
                show(cs, bold, 8, CYAN, pxx + barW / 2 - textWidth(bold, 8, pv) / 2, bottom + pH + 4, pv);
            }
            String lbl = quarterly ? ("Q" + m) : monthAbbr(m);
            show(cs, font, S_SMALL, MUTED, x + i * slot + slot / 2 - textWidth(font, S_SMALL, lbl) / 2, bottom - 14, lbl);
        }
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, bottom - 34, 10, 10);
        cs.fill();
        show(cs, font, S_SMALL, MUTED, x + 14, bottom - 33, "ปีที่เลือก" + (curYear != null ? " (" + curYear + ")" : ""));
        cs.setNonStrokingColor(CYAN);
        cs.addRect(x + 130, bottom - 34, 10, 10);
        cs.fill();
        show(cs, font, S_SMALL, MUTED, x + 144, bottom - 33, "ปีก่อนหน้า" + (prevYear != null ? " (" + prevYear + ")" : ""));
    }

    /** แยก label "M/YYYY" หรือ "Qn/YYYY" → [index, year, type] ; type = "Q" | "M" ; คืน null ถ้า parse ไม่ได้ */
    private String[] period(String label) {
        if (label == null || label.isBlank()) {
            return null;
        }
        try {
            String s = label.trim();
            if (s.startsWith("Q")) {
                String[] p = s.split("/");
                return new String[]{p[0].substring(1), p.length > 1 ? p[1] : "", "Q"};
            }
            String[] p = s.split("/");
            return new String[]{p[0], p.length > 1 ? p[1] : "", "M"};
        } catch (Exception e) {
            return null;
        }
    }

    private String monthAbbr(int m) {
        String[] th = {"", "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.", "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."};
        return (m >= 1 && m <= 12) ? th[m] : String.valueOf(m);
    }

    /** Heatmap ปฏิทิน (จันทร์->อาทิตย์) */
    private void heatmapGrid(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w,
                             List<AuditReportModel.HeatmapCell> cells) throws IOException {
        Map<java.time.LocalDate, Long> map = new LinkedHashMap<>();
        java.time.LocalDate min = null;
        java.time.LocalDate max = null;
        for (AuditReportModel.HeatmapCell c : cells) {
            map.put(c.getDate(), c.getCount());
            if (min == null || c.getDate().isBefore(min)) {
                min = c.getDate();
            }
            if (max == null || c.getDate().isAfter(max)) {
                max = c.getDate();
            }
        }
        if (min == null) {
            return;
        }
        java.time.LocalDate start = min.minusDays((min.getDayOfWeek().getValue() + 6) % 7);
        int weeks = (int) (java.time.temporal.ChronoUnit.DAYS.between(start, max) / 7) + 1;
        float gap = 3;
        float cell = Math.min(18, (w - 34 - weeks * gap) / Math.max(1, weeks));
        if (cell < 6) {
            cell = 6;
        }
        String[] days = {"จ", "อ", "พ", "พ", "ศ", "ส", "อา"};
        for (int d = 0; d < 7; d++) {
            show(cs, font, S_SMALL, MUTED, x, y - 14 - d * (cell + gap), days[d]);
        }
        for (int wi = 0; wi < weeks; wi++) {
            for (int d = 0; d < 7; d++) {
                java.time.LocalDate date = start.plusDays((long) wi * 7 + d);
                long cnt = map.getOrDefault(date, 0L);
                cs.setNonStrokingColor(heatColor(cnt));
                cs.addRect(x + 22 + wi * (cell + gap), y - 22 - d * (cell + gap), cell, cell);
                cs.fill();
            }
        }
        float ly = y - 22 - 7 * (cell + gap) - 12;
        show(cs, font, S_SMALL, MUTED, x, ly + 2, "ความถี่:");
        float lx = x + 44;
        for (long v : new long[]{0, 1, 2, 3, 4}) {
            cs.setNonStrokingColor(heatColor(v));
            cs.addRect(lx, ly, 10, 10);
            cs.fill();
            lx += 14;
        }
        show(cs, font, S_SMALL, MUTED, lx + 4, ly + 2, "มาก");
    }

    private Color heatColor(long cnt) {
        if (cnt <= 0) {
            return LIGHT;
        }
        if (cnt == 1) {
            return new Color(0xED, 0xE9, 0xFE);
        }
        if (cnt == 2) {
            return new Color(0xC4, 0xB5, 0xFD);
        }
        if (cnt == 3) {
            return new Color(0x8B, 0x5C, 0xF6);
        }
        return BRAND;
    }

    /** หน้า "ผู้มีส่วนร่วมมากที่สุด" (Top requesters / assignees) */
    private void peoplePage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "ผู้มีส่วนร่วมมากที่สุด");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 28;
            float colW = (w - margin * 2 - 20) / 2f;
            if (m.isIncludeRequesters() && m.getTopRequesters() != null && !m.getTopRequesters().isEmpty()) {
                sectionTitle(cs, bold, margin, y, colW, "Top 5 ผู้ยื่นคำขอ");
                horizontalBars(cs, font, bold, margin, y - 24, colW, m.getTopRequesters(), 5);
            }
            if (m.isIncludeAssignees() && m.getTopAssignees() != null && !m.getTopAssignees().isEmpty()) {
                sectionTitle(cs, bold, margin + colW + 20, y, colW, "Top 5 ผู้รับผิดชอบ");
                horizontalBars(cs, font, bold, margin + colW + 20, y - 24, colW, m.getTopAssignees(), 5);
            }
        }
    }

    /** รวมเดือนเป็นไตรมาส (เมื่อมีมากกว่า 12 เดือน) */
    private List<AuditReportModel.MonthBucket> aggregateQuarters(List<AuditReportModel.MonthBucket> months) {
        Map<String, Long> q = new LinkedHashMap<>();
        for (AuditReportModel.MonthBucket b : months) {
            String key = quarterLabel(b.getLabel());
            q.merge(key, b.getCount(), Long::sum);
        }
        List<AuditReportModel.MonthBucket> out = new ArrayList<>();
        for (Map.Entry<String, Long> e : q.entrySet()) {
            out.add(new AuditReportModel.MonthBucket(e.getKey(), e.getValue()));
        }
        return out;
    }

    private String quarterLabel(String monthLabel) {
        try {
            String[] p = monthLabel.split("/");
            int mm = Integer.parseInt(p[0]);
            String yy = p.length > 1 ? p[1] : "";
            int qn = (mm - 1) / 3 + 1;
            return "Q" + qn + "/" + yy;
        } catch (Exception e) {
            return monthLabel;
        }
    }

    /* ============================== ตารางรายละเอียด (ประเภท → ระบบ) ============================== */

    private static final class Cur {
        PDPage page;
        PDPageContentStream cs;
        float y;
    }

    private void detailPages(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m,
                             List<AuditTypeStats.TypeStat> types, Map<String, String> typeByCode) throws IOException {
        List<AuditItemDto> items = m.getItems() == null ? List.of() : m.getItems();
        if (items.isEmpty()) {
            PDPage page = landscapePage(doc);
            PDRectangle box = page.getMediaBox();
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                topStrip(cs, box);
                show(cs, bold, 18, INDIGO, 40, box.getHeight() - 60, "รายละเอียดคำร้อง");
                show(cs, font, 12, MUTED, 40, box.getHeight() - 90, "ไม่พบรายการตามตัวกรอง");
            }
            return;
        }

        // ประเภท → ระบบ → รายการ (คงลำดับ ประเภทตาม AuditTypeStats)
        Map<String, Map<String, List<AuditItemDto>>> byType = new LinkedHashMap<>();
        for (AuditTypeStats.TypeStat t : types) {
            byType.put(t.key(), new LinkedHashMap<>());
        }
        for (AuditItemDto it : items) {
            String tk = typeByCode.getOrDefault(safe(it.getChangeCode()), "UNKNOWN");
            String sys = it.getSystemName() == null || it.getSystemName().isBlank() ? "ไม่ระบุระบบ" : it.getSystemName();
            byType.computeIfAbsent(tk, k -> new LinkedHashMap<>())
                    .computeIfAbsent(sys, k -> new ArrayList<>()).add(it);
        }

        // 770 = A4 แนวนอน (842) − ขอบซ้ายขวา 36
        final float[] cols = {84, 150, 70, 46, 58, 86, 56, 56, 84, 76};
        String[] heads = {"เลขที่คำขอ", "หัวข้อ", "ระบบ", "Scope", "ประเภท", "สถานะ", "วันที่สร้าง", "วันที่ปิด", "ผู้ยื่นคำขอ", "ผู้รับผิดชอบ"};
        float margin = 36;

        Cur c = new Cur();
        try {
            newDetailPage(doc, bold, c, cols, heads, margin, true);
            int shown = 0;
            boolean cut = false;

            outer:
            for (Map.Entry<String, Map<String, List<AuditItemDto>>> te : byType.entrySet()) {
                if (te.getValue().isEmpty()) {
                    continue;
                }
                String tk = te.getKey();
                Color tc = new Color(AuditTypeStats.rgb(tk));
                String tLabel = AuditTypeStats.label(tk);
                int tCount = 0;
                for (List<AuditItemDto> l : te.getValue().values()) {
                    tCount += l.size();
                }

                // คำนวณความสูงของแถวแรกจริงๆ ก่อนตัดสินใจขึ้นหน้าใหม่ — กันไม่ให้แถบหัวข้อ/หัวระบบ
                // ลอยค้างท้ายหน้าโดยที่แถวแรกของมัน (ซึ่งอาจขึ้นหลายบรรทัดเพราะข้อความยาว) ล้นไปอีกหน้า
                Map.Entry<String, List<AuditItemDto>> firstSys = te.getValue().entrySet().iterator().next();
                AuditItemDto firstItem = firstSys.getValue().isEmpty() ? null : firstSys.getValue().get(0);
                float firstRowH = firstItem == null ? ROW_H : rowHeightFor(font, cols, rowValsFor(tLabel, firstItem));
                float neededForType = (ROW_H + 3) + ROW_H + firstRowH;
                if (c.y < CONTENT_BOTTOM + neededForType) {
                    newDetailPage(doc, bold, c, cols, heads, margin, false);
                }
                typeBand(c.cs, bold, margin, c.y, cols, tLabel + "   ·   " + tCount + " รายการ", tc);
                c.y -= ROW_H + 3;

                for (Map.Entry<String, List<AuditItemDto>> se : te.getValue().entrySet()) {
                    AuditItemDto firstOfGroup = se.getValue().isEmpty() ? null : se.getValue().get(0);
                    float firstGroupRowH = firstOfGroup == null ? ROW_H : rowHeightFor(font, cols, rowValsFor(tLabel, firstOfGroup));
                    float neededForGroup = ROW_H + firstGroupRowH;
                    if (c.y < CONTENT_BOTTOM + neededForGroup) {
                        newDetailPage(doc, bold, c, cols, heads, margin, false);
                        typeBand(c.cs, bold, margin, c.y, cols, tLabel + "   (ต่อ)", tc);
                        c.y -= ROW_H + 3;
                    }
                    groupHeader(c.cs, bold, margin, c.y, cols, "ระบบ: " + safe(se.getKey()) + "  (" + se.getValue().size() + " รายการ)");
                    c.y -= ROW_H;

                    boolean rowAlt = false;
                    for (AuditItemDto it : se.getValue()) {
                        if (shown >= MAX_TABLE_ROWS) {
                            cut = true;
                            break outer;
                        }
                        String[] vals = rowValsFor(tLabel, it);
                        float rowH = rowHeightFor(font, cols, vals);
                        if (c.y - rowH < CONTENT_BOTTOM) {
                            newDetailPage(doc, bold, c, cols, heads, margin, false);
                            typeBand(c.cs, bold, margin, c.y, cols, tLabel + "   (ต่อ)", tc);
                            c.y -= ROW_H + 3;
                            groupHeader(c.cs, bold, margin, c.y, cols, "ระบบ: " + safe(se.getKey()) + "  (ต่อ)");
                            c.y -= ROW_H;
                            rowAlt = false;
                        }
                        tableRow(c.cs, font, bold, margin, c.y, cols, vals, rowAlt, tc, rowH);
                        rowAlt = !rowAlt;
                        c.y -= rowH;
                        shown++;
                    }
                }
                c.y -= 4;
            }

            if (m.getTruncatedCount() > 0 || cut) {
                // กัน "หมายเหตุ" ไปชน footer — ถ้าไม่พอก็ขึ้นหน้าใหม่ก่อน
                if (c.y - 16 < CONTENT_BOTTOM) {
                    newDetailPage(doc, bold, c, cols, heads, margin, false);
                }
                c.y -= 6;
                show(c.cs, font, 11, ROSE, margin, c.y, "หมายเหตุ: แสดง " + MAX_TABLE_ROWS + " รายการแรก — ดูรายละเอียดทั้งหมดได้ในไฟล์ Excel");
            }
        } finally {
            if (c.cs != null) {
                c.cs.close();
            }
        }
    }

    private void newDetailPage(PDDocument doc, PDType0Font bold, Cur c, float[] cols, String[] heads,
                               float margin, boolean first) throws IOException {
        if (c.cs != null) {
            c.cs.close();
        }
        c.page = landscapePage(doc);
        c.cs = new PDPageContentStream(doc, c.page);
        PDRectangle box = c.page.getMediaBox();
        topStrip(c.cs, box);
        c.y = box.getHeight() - 60;
        show(c.cs, bold, 18, INDIGO, margin, c.y,
                first ? "รายละเอียดคำร้องทั้งหมด (จัดกลุ่มตามประเภทและระบบ)" : "รายละเอียดคำร้อง (ต่อ)");
        c.y -= 30;
        tableHeader(c.cs, bold, margin, c.y, cols, heads);
        c.y -= ROW_H;
    }

    /** แถบหัวประเภท: พื้นจางตามสีประเภท + แถบสีเข้มด้านซ้าย */
    private void typeBand(PDPageContentStream cs, PDType0Font bold, float x, float y, float[] cols, String label, Color tc) throws IOException {
        cs.setNonStrokingColor(blend(tc, 0.14f));
        cs.addRect(x, y - 4, totalWidth(cols), ROW_H);
        cs.fill();
        cs.setNonStrokingColor(tc);
        cs.addRect(x, y - 4, 4, ROW_H);
        cs.fill();
        show(cs, bold, 11, tc, x + 12, y + 1, label);
    }

    private void groupHeader(PDPageContentStream cs, PDType0Font bold, float margin, float y, float[] cols, String label) throws IOException {
        cs.setNonStrokingColor(LIGHT);
        cs.addRect(margin, y - 4, totalWidth(cols), ROW_H);
        cs.fill();
        show(cs, bold, 10, INDIGO, margin + 14, y + 1, label);
    }

    /* ============================== DRAW HELPERS ============================== */

    private void kpi(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                     String label, long value, Color accent) throws IOException {
        kpi(cs, font, bold, x, y, w, h, label, value, accent, "", null);
    }

    private void kpi(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                     String label, long value, Color accent, String suffix) throws IOException {
        kpi(cs, font, bold, x, y, w, h, label, value, accent, suffix, null);
    }

    private void kpi(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                     String label, long value, Color accent, Integer trendPct) throws IOException {
        kpi(cs, font, bold, x, y, w, h, label, value, accent, "", trendPct);
    }

    private void kpi(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                     String label, long value, Color accent, String suffix, Integer trendPct) throws IOException {
        kpiText(cs, font, bold, x, y, w, h, label, String.valueOf(value) + suffix, accent, trendPct);
    }

    private void kpi(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                     String label, String value, Color accent) throws IOException {
        kpiText(cs, font, bold, x, y, w, h, label, value, accent, null);
    }

    /** การ์ด KPI มุมโค้ง + เงาบาง + แถบสีด้านซ้าย */
    private void kpiText(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                         String label, String value, Color accent, Integer trendPct) throws IOException {
        fillRound(cs, x + 1.5f, y - h - 1.5f, w, h, 8, SHADOW);
        fillRound(cs, x, y - h, w, h, 8, Color.WHITE);
        strokeRound(cs, x, y - h, w, h, 8, BORDER, 0.8f);
        fillRound(cs, x + 10, y - h + 12, 4, h - 24, 2, accent);
        show(cs, font, S_BODY, MUTED, x + 24, y - 22, label);
        float vx = x + 24;
        float vy = y - 62;
        show(cs, bold, S_KPI, accent, vx, vy, value);
        if (trendPct != null && trendPct != 0) {
            float vw = textWidth(bold, S_KPI, value);
            boolean up = trendPct > 0;
            trendArrow(cs, vx + vw + 14, vy + 8, up, up ? EMERALD : ROSE);
            show(cs, font, S_SMALL, up ? EMERALD : ROSE, vx + vw + 22, vy + 4, (up ? "+" : "") + trendPct + "%");
        }
    }

    /** หัวข้อ section แบบ chip (พื้นอ่อน + แถบสีซ้าย) + เส้นจางไปทางขวา */
    private void sectionTitle(PDPageContentStream cs, PDType0Font bold, float x, float y, float w, String text) throws IOException {
        float tw = textWidth(bold, S_H2, text);
        float chipW = tw + 24;
        float chipH = 22;
        fillRound(cs, x, y - 4, chipW, chipH, 5, CHIP_BG);
        fillRound(cs, x, y - 4, 3, chipH, 1.5f, BRAND);
        show(cs, bold, S_H2, INDIGO, x + 11, y + 2, text);
        line(cs, x + chipW + 10, y + 6, x + w, y + 6, BORDER);
    }

    /** แถบสีบนสุดของทุกหน้าเนื้อหา */
    private void topStrip(PDPageContentStream cs, PDRectangle box) throws IOException {
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(0, box.getHeight() - 8, box.getWidth(), 8);
        cs.fill();
        cs.setNonStrokingColor(BRAND);
        cs.addRect(0, box.getHeight() - 11, box.getWidth(), 3);
        cs.fill();
    }

    /** ผสมสีกับสีขาว (ratio 0..1 ยิ่งน้อยยิ่งจาง) */
    private Color blend(Color c, float ratio) {
        int r = Math.round(255 - (255 - c.getRed()) * ratio);
        int g = Math.round(255 - (255 - c.getGreen()) * ratio);
        int b = Math.round(255 - (255 - c.getBlue()) * ratio);
        return new Color(r, g, b);
    }

    private void roundPath(PDPageContentStream cs, float x, float y, float w, float h, float r) throws IOException {
        float rr = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
        float k = 0.5523f * rr;
        cs.moveTo(x + rr, y);
        cs.lineTo(x + w - rr, y);
        cs.curveTo(x + w - rr + k, y, x + w, y + rr - k, x + w, y + rr);
        cs.lineTo(x + w, y + h - rr);
        cs.curveTo(x + w, y + h - rr + k, x + w - rr + k, y + h, x + w - rr, y + h);
        cs.lineTo(x + rr, y + h);
        cs.curveTo(x + rr - k, y + h, x, y + h - rr + k, x, y + h - rr);
        cs.lineTo(x, y + rr);
        cs.curveTo(x, y + rr - k, x + rr - k, y, x + rr, y);
        cs.closePath();
    }

    private void fillRound(PDPageContentStream cs, float x, float y, float w, float h, float r, Color fill) throws IOException {
        cs.setNonStrokingColor(fill);
        roundPath(cs, x, y, w, h, r);
        cs.fill();
    }

    private void strokeRound(PDPageContentStream cs, float x, float y, float w, float h, float r, Color stroke, float lw) throws IOException {
        cs.setStrokingColor(stroke);
        cs.setLineWidth(lw);
        roundPath(cs, x, y, w, h, r);
        cs.stroke();
    }

    private void roundedBox(PDPageContentStream cs, float x, float y, float w, float h, float r, Color fill, Color border) throws IOException {
        fillRound(cs, x, y, w, h, r, fill);
        strokeRound(cs, x, y, w, h, r, border, 0.9f);
    }

    /** หน้าคอขวดของกระบวนการ (Bottleneck) — แท่งแนวนอนเรียงมาก→น้อย */
    private void bottleneckPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "คอขวดของกระบวนการ (Bottleneck Analysis)");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 26;
            show(cs, font, S_SMALL, MUTED, margin, y, "ระยะเวลาเฉลี่ยของแต่ละขั้นตอน (วัน) — เรียงจากมากไปน้อย (ขั้นที่ใช้เวลานานสุด = คอขวด)");
            y -= 34;
            horizontalBarsDouble(cs, font, bold, margin, y, w - margin * 2, m.getBottleneck(), "วัน");
        }
    }

    private void horizontalBarsDouble(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w,
                                      List<AuditReportModel.BottleneckPhase> phases, String unit) throws IOException {
        if (phases == null || phases.isEmpty()) {
            return;
        }
        double max = phases.stream().mapToDouble(AuditReportModel.BottleneckPhase::getAvgDays).max().orElse(1);
        if (max <= 0) {
            max = 1;
        }
        float barH = 18;
        float gap = 10;
        float labelW = 190;
        float barArea = w - labelW - 80;
        int n = phases.size();
        for (int g = 0; g <= 4; g++) {
            float gx = x + labelW + barArea * g / 4f;
            line(cs, gx, y - n * (barH + gap) - 4, gx, y, new Color(0xEE, 0xF2, 0xF7));
        }
        for (int i = 0; i < n; i++) {
            AuditReportModel.BottleneckPhase ph = phases.get(i);
            float by = y - (i + 1) * (barH + gap);
            if (i % 2 == 1) {
                cs.setNonStrokingColor(LIGHT);
                cs.addRect(x, by - 2, w, barH + 4);
                cs.fill();
            }
            show(cs, font, S_BODY, INK, x, by + 3, truncate(font, S_BODY, safe(ph.getLabel()), labelW - 8));
            float bw = (float) (barArea * ph.getAvgDays() / max);
            fillRound(cs, x + labelW, by, Math.max(4f, bw), barH, 4, i == 0 ? ROSE : BRAND);
            show(cs, bold, S_BODY, i == 0 ? ROSE : INDIGO, x + labelW + bw + 6, by + 3,
                    formatDays(ph.getAvgDays()) + " " + unit);
        }
    }

    /** หน้า "ความเสี่ยง & การกู้คืนระบบ" */
    private void riskRollbackPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            topStrip(cs, box);
            show(cs, bold, S_H1, INDIGO, margin, y, "ความเสี่ยง & การกู้คืนระบบ");
            y -= 14;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 30;

            if (m.getRiskSystems() != null && !m.getRiskSystems().isEmpty()) {
                sectionTitle(cs, bold, margin, y, w - margin * 2, "Top Risk Systems (อัตรายุติ/ไม่สำเร็จสูงสุด)");
                y -= 30;
                y = riskTable(cs, font, bold, margin, y, m.getRiskSystems());
                y -= 18;
            }

            if (m.getRollbackTotal() > 0) {
                sectionTitle(cs, bold, margin, y, w - margin * 2, "Rollback Summary");
                y -= 30;
                show(cs, font, S_BODY, INK, margin, y, "จำนวน rollback ในช่วงที่เลือก: " + m.getRollbackTotal()
                        + " ครั้ง (" + m.getRollbackRatePct() + "% ของ CR ทั้งหมด)");
                y -= 18;
                if (m.getRollbackBySystem() != null && !m.getRollbackBySystem().isEmpty()) {
                    horizontalBars(cs, font, bold, margin, y, w - margin * 2, m.getRollbackBySystem(), 6);
                }
            }
        }
    }

    private float riskTable(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y,
                            List<AuditReportModel.RiskSystem> risks) throws IOException {
        float[] cols = {240, 80, 100, 78};
        String[] heads = {"ระบบ", "CR ทั้งหมด", "ยุติ/ไม่สำเร็จ", "อัตรา (%)"};
        float rowH = 22;
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, totalWidth(cols), rowH);
        cs.fill();
        float cx = x + 6;
        for (int i = 0; i < heads.length; i++) {
            show(cs, bold, S_SMALL, Color.WHITE, cx, y + 2, heads[i]);
            cx += cols[i];
        }
        y -= rowH;
        boolean alt = false;
        for (AuditReportModel.RiskSystem rs : risks) {
            if (alt) {
                cs.setNonStrokingColor(new Color(0xFA, 0xFB, 0xFD));
                cs.addRect(x, y - 4, totalWidth(cols), rowH);
                cs.fill();
            }
            cx = x + 6;
            String[] vals = {truncate(font, S_SMALL, safe(rs.getName()), cols[0] - 10), String.valueOf(rs.getTotal()),
                    String.valueOf(rs.getFailed()), rs.getRatePct() + "%"};
            for (int i = 0; i < vals.length; i++) {
                show(cs, font, S_SMALL, i == 3 ? ROSE : INK, cx, y + 2, vals[i]);
                cx += cols[i];
            }
            line(cs, x, y - 4, x + totalWidth(cols), y - 4, BORDER);
            y -= rowH;
            alt = !alt;
        }
        return y;
    }

    private Integer trendOf(long cur, long prev) {
        if (prev <= 0) {
            return null;
        }
        int pct = (int) Math.round((cur - prev) * 100.0 / prev);
        return pct == 0 ? null : pct;
    }

    /** Donut chart สัดส่วนสถานะ + legend (มี %) */
    private void donutChart(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, AuditSummaryDtoView v) throws IOException {
        long total = Math.max(1, v.total);
        float d = 150;
        float cx = x + d / 2 + 10;
        float cy = y - d / 2;
        float r = d / 2;
        Color[] colors = {EMERALD, AMBER, ROSE, new Color(0x94, 0xA3, 0xB8)};
        long[] vals = {v.closedSuccess, v.inProgress, v.failed, v.draft};
        String[] labels = {"ปิดสำเร็จ", "กำลังดำเนินการ", "ยุติ/ไม่อนุมัติ/ยกเลิก", "ร่าง"};

        float start = 90f;
        for (int i = 0; i < vals.length; i++) {
            if (vals[i] <= 0) {
                continue;
            }
            float sweep = 360f * vals[i] / total;
            fillWedge(cs, cx, cy, r, start, sweep, colors[i]);
            start += sweep;
        }
        fillCircle(cs, cx, cy, r * 0.58f, Color.WHITE);
        String totalStr = String.valueOf(v.total);
        show(cs, bold, 18, INDIGO, cx - textWidth(bold, 18, totalStr) / 2, cy - 4, totalStr);
        show(cs, font, S_SMALL, MUTED, cx - textWidth(font, S_SMALL, "ทั้งหมด") / 2, cy - 18, "ทั้งหมด");

        float lx = x + d + 40;
        float ly = y - 16;
        for (int i = 0; i < vals.length; i++) {
            fillRound(cs, lx, ly - 2, 10, 10, 3, colors[i]);
            int pct = (int) Math.round(vals[i] * 100.0 / total);
            show(cs, font, S_BODY, INK, lx + 16, ly - 1, labels[i] + "  " + vals[i] + " (" + pct + "%)");
            ly -= 26;
        }
    }

    private void fillWedge(PDPageContentStream cs, float cx, float cy, float r, float startDeg, float sweepDeg, Color color) throws IOException {
        if (sweepDeg <= 0) {
            return;
        }
        float sweep = Math.min(sweepDeg, 359.9f);
        double start = Math.toRadians(startDeg);
        double end = Math.toRadians(startDeg + sweep);
        cs.setNonStrokingColor(color);
        cs.moveTo(cx, cy);
        cs.lineTo((float) (cx + r * Math.cos(start)), (float) (cy + r * Math.sin(start)));
        double seg = Math.toRadians(90);
        double a = start;
        while (a < end - 1e-6) {
            double next = Math.min(a + seg, end);
            arcSegment(cs, cx, cy, r, a, next);
            a = next;
        }
        cs.closePath();
        cs.fill();
    }

    private void arcSegment(PDPageContentStream cs, float cx, float cy, float r, double a1, double a2) throws IOException {
        double delta = a2 - a1;
        double k = 4.0 / 3.0 * Math.tan(delta / 4.0);
        float x1 = (float) (cx + r * Math.cos(a1));
        float y1 = (float) (cy + r * Math.sin(a1));
        float x2 = (float) (cx + r * Math.cos(a2));
        float y2 = (float) (cy + r * Math.sin(a2));
        float c1x = (float) (x1 - k * r * Math.sin(a1));
        float c1y = (float) (y1 + k * r * Math.cos(a1));
        float c2x = (float) (x2 + k * r * Math.sin(a2));
        float c2y = (float) (y2 - k * r * Math.cos(a2));
        cs.curveTo(c1x, c1y, c2x, c2y, x2, y2);
    }

    private void fillCircle(PDPageContentStream cs, float cx, float cy, float r, Color color) throws IOException {
        cs.setNonStrokingColor(color);
        float k = 0.5523f * r;
        cs.moveTo(cx, cy + r);
        cs.curveTo(cx + k, cy + r, cx + r, cy + k, cx + r, cy);
        cs.curveTo(cx + r, cy - k, cx + k, cy - r, cx, cy - r);
        cs.curveTo(cx - k, cy - r, cx - r, cy - k, cx - r, cy);
        cs.curveTo(cx - r, cy + k, cx - k, cy + r, cx, cy + r);
        cs.closePath();
        cs.fill();
    }

    /** ลูกศรขึ้น/ลงเล็กๆ สำหรับ trend */
    private void trendArrow(PDPageContentStream cs, float x, float y, boolean up, Color color) throws IOException {
        cs.setNonStrokingColor(color);
        if (up) {
            cs.moveTo(x, y + 7);
            cs.lineTo(x - 5, y - 1);
            cs.lineTo(x + 5, y - 1);
        } else {
            cs.moveTo(x, y - 1);
            cs.lineTo(x - 5, y + 7);
            cs.lineTo(x + 5, y + 7);
        }
        cs.closePath();
        cs.fill();
    }

    /**
     * ตาราง cross-tab: ความเร่งด่วน (แถว) × ระดับผลกระทบ (คอลัมน์) — คำนวณจาก model.getRows()
     * คืนค่า y ของแถวล่างสุดที่วาด
     */
    private float urgencyImpactTable(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, AuditReportModel m) throws IOException {
        List<AuditExportRow> rows = m.getRows() == null ? List.of() : m.getRows();
        String[] impLabels = {"ปานกลาง (MEDIUM)", "สูง (HIGH)"};
        String[] urgLabels = {"เร่งด่วน", "ไม่เร่งด่วน"};
        long[][] grid = new long[2][2];
        for (var r : rows) {
            int ri = r.getUrgency() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel.URGENT ? 0 : 1;
            int ci = r.getImpactLevel() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel.HIGH ? 1 : 0;
            grid[ri][ci]++;
        }
        float colW = 110;
        float firstW = 120;
        float rowH = 22;
        // header
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, firstW + colW * 2, rowH);
        cs.fill();
        float cx = x + 6;
        show(cs, bold, 10, Color.WHITE, cx, y + 2, "ความเร่งด่วน \\ ผลกระทบ");
        cx += firstW;
        for (String h : impLabels) {
            show(cs, bold, 10, Color.WHITE, cx + 6, y + 2, h);
            cx += colW;
        }
        y -= rowH;
        for (int r = 0; r < 2; r++) {
            cs.setNonStrokingColor(r % 2 == 0 ? new Color(0xFA, 0xFA, 0xFC) : LIGHT);
            cs.addRect(x, y - 4, firstW + colW * 2, rowH);
            cs.fill();
            show(cs, bold, 10, INK, x + 6, y + 2, urgLabels[r]);
            cx = x + firstW;
            for (int c = 0; c < 2; c++) {
                show(cs, font, 10, INK, cx + 6, y + 2, String.valueOf(grid[r][c]));
                cx += colW;
            }
            line(cs, x, y - 4, x + firstW + colW * 2, y - 4, BORDER);
            y -= rowH;
        }
        return y;
    }

    private String formatDays(double d) {
        return String.valueOf(Math.round(d * 10) / 10.0);
    }

    private void horizontalBars(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w,
                                List<com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto> groups, int max) throws IOException {
        if (groups == null || groups.isEmpty()) {
            show(cs, font, 11, MUTED, x, y, "ไม่มีข้อมูล");
            return;
        }
        long maxCount = groups.stream().mapToLong(com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto::getCount).max().orElse(1);
        float barH = 16;
        float gap = 8;
        float labelW = 150;
        float barArea = w - labelW - 50;
        int n = Math.min(max, groups.size());

        // gridline จางๆ ตามสเกล (0/25/50/75/100%)
        for (int g = 0; g <= 4; g++) {
            float gx = x + labelW + barArea * g / 4f;
            line(cs, gx, y - n * (barH + gap) - 4, gx, y, new Color(0xEE, 0xF2, 0xF7));
        }

        for (int i = 0; i < n; i++) {
            com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto g = groups.get(i);
            float by = y - (i + 1) * (barH + gap);
            if (i % 2 == 1) {
                cs.setNonStrokingColor(LIGHT);
                cs.addRect(x, by - 2, w, barH + 4);
                cs.fill();
            }
            show(cs, font, 11, INK, x, by + 3, truncate(font, 11, safe(g.getLabel()), labelW - 8));
            float bw = barArea * g.getCount() / maxCount;
            fillRound(cs, x + labelW, by, Math.max(4f, bw), barH, 4, BRAND);
            show(cs, bold, 11, INDIGO, x + labelW + bw + 6, by + 3, String.valueOf(g.getCount()));
        }
    }

    private void verticalBars(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float bottom, float w, float height,
                              List<AuditReportModel.MonthBucket> months) throws IOException {
        if (months == null || months.isEmpty()) {
            show(cs, font, 11, MUTED, x, bottom + height / 2, "ไม่มีข้อมูล");
            return;
        }
        long max = months.stream().mapToLong(AuditReportModel.MonthBucket::getCount).max().orElse(1);
        float usable = height - 14;   // เผื่อที่ด้านบนให้ป้ายตัวเลข ไม่ให้แท่งชนขอบ
        // gridline แนวนอน 3 เส้น + ป้ายค่าแกน Y
        for (int g = 1; g <= 3; g++) {
            float gy = bottom + height * g / 4f;
            float val = max * g / 4f;
            line(cs, x, gy, x + w, gy, new Color(0xEE, 0xF2, 0xF7));
            show(cs, font, 9, MUTED, x - 30, gy - 3, String.valueOf(Math.round(val)));
        }
        cs.setNonStrokingColor(BORDER);
        cs.addRect(x, bottom, w, 0.8f);
        cs.fill();

        int n = months.size();
        float slot = w / n;
        float barW = Math.min(48, slot * 0.62f);
        for (int i = 0; i < n; i++) {
            AuditReportModel.MonthBucket b = months.get(i);
            float bh = usable * b.getCount() / Math.max(1, max);
            float bx = x + i * slot + (slot - barW) / 2;
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(bx, bottom, barW, bh);
            cs.fill();

            // ป้ายตัวเลข: จัดกึ่งกลาง เหนือแท่งเสมอ (มี headroom ด้านบน ไม่ให้ชนขอบ/หาย)
            String val = String.valueOf(b.getCount());
            float vx = bx + barW / 2 - textWidth(bold, 10, val) / 2;
            show(cs, bold, 10, INDIGO, vx, bottom + bh + 4, val);
            // ป้ายเดือน: จัดกึ่งกลาง — ถ้าที่ไม่พอให้ย่อเหลือเลขเดือน กันซ้อนทับกัน
            String lbl = b.getLabel();
            if (lbl != null && lbl.indexOf('/') > 0 && textWidth(font, 9, lbl) > slot - 2) {
                lbl = lbl.substring(0, lbl.indexOf('/'));
            }
            show(cs, font, 9, MUTED, bx + barW / 2 - textWidth(font, 9, lbl) / 2, bottom - 14, lbl);
        }
    }

    /** คอลัมน์ในตารางรายละเอียดที่ต้องขึ้นบรรทัดใหม่แทนการตัดท้ายด้วย "…" เมื่อข้อความยาวเกินความกว้างคอลัมน์ */
    private static final int[] WRAP_COLS = {1, 2, 5, 8, 9};

    private boolean isWrapCol(int i) {
        for (int idx : WRAP_COLS) {
            if (idx == i) {
                return true;
            }
        }
        return false;
    }

    /** ค่าของแถวในตารางรายละเอียด (ใช้ทั้งตอนคำนวณความสูงล่วงหน้าและตอนวาดจริง) */
    private String[] rowValsFor(String tLabel, AuditItemDto it) {
        return new String[]{
                safe(it.getChangeCode()), safe(it.getTitle()), safe(it.getSystemName()),
                (it.getSystemInScope() == null ? "—" : (it.getSystemInScope() ? "ใน scope" : "นอก scope")),
                tLabel,
                statusLabel(it.getStatus()), it.getCreatedAt() != null ? D.format(it.getCreatedAt().toLocalDate()) : "—",
                it.getClosedAt() != null ? D.format(it.getClosedAt().toLocalDate()) : "—",
                safe(it.getRequesterName()), String.join(", ", it.getAssigneeNames() == null ? List.of() : it.getAssigneeNames())
        };
    }

    /** จำนวนบรรทัดมากที่สุดที่จำเป็นในแถวนี้ หลังขึ้นบรรทัดใหม่ตามความกว้างคอลัมน์ */
    private int maxLinesForRow(PDType0Font font, float[] cols, String[] vals) {
        int maxLines = 1;
        for (int idx : WRAP_COLS) {
            if (idx < vals.length && idx < cols.length) {
                int n = Math.max(1, wrap(font, 10, safe(vals[idx]), cols[idx] - 10).size());
                maxLines = Math.max(maxLines, n);
            }
        }
        return maxLines;
    }

    /** ความสูงจริงที่แถวนี้ต้องใช้ (มากกว่า ROW_H เมื่อมีคอลัมน์ไหนขึ้นหลายบรรทัด) */
    private float rowHeightFor(PDType0Font font, float[] cols, String[] vals) {
        int lines = maxLinesForRow(font, cols, vals);
        return lines <= 1 ? ROW_H : (lines * ROW_LINE_H + 6);
    }

    private void tableHeader(PDPageContentStream cs, PDType0Font bold, float x, float y, float[] cols, String[] heads) throws IOException {
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, totalWidth(cols), 20);
        cs.fill();
        float cx = x + 6;
        for (int i = 0; i < heads.length; i++) {
            show(cs, bold, 10, Color.WHITE, cx, y + 1, truncate(bold, 10, heads[i], cols[i] - 8));
            cx += cols[i];
        }
    }

    /**
     * แถวรายละเอียด — คอลัมน์ที่ 4 (index 3) เป็นชิปสีตามประเภท
     * คอลัมน์ใน WRAP_COLS จะขึ้นบรรทัดใหม่แทนการตัดท้ายด้วย "…" เมื่อข้อความยาวเกินความกว้างคอลัมน์
     * rowH คือความสูงจริงของแถว (จาก rowHeightFor) — มากกว่า ROW_H เมื่อมีข้อความขึ้นหลายบรรทัด
     */
    private void tableRow(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float[] cols,
                          String[] vals, boolean alt, Color typeColor, float rowH) throws IOException {
        float dividerY = y - (rowH - (ROW_H - 4));
        if (alt) {
            cs.setNonStrokingColor(new Color(0xFA, 0xFB, 0xFD));
            cs.addRect(x, dividerY, totalWidth(cols), rowH);
            cs.fill();
        }
        float cx = x + 6;
        for (int i = 0; i < vals.length; i++) {
            if (i == 3 && typeColor != null) {
                String lbl = truncate(bold, 8f, safe(vals[i]), cols[i] - 18);
                float pw = Math.min(cols[i] - 8, textWidth(bold, 8f, lbl) + 10);
                fillRound(cs, cx, y - 2, pw, 12, 6, typeColor);
                show(cs, bold, 8f, Color.WHITE, cx + 5, y + 1, lbl);
            } else if (isWrapCol(i)) {
                List<String> lines = wrap(font, 10, safe(vals[i]), cols[i] - 10);
                if (lines.isEmpty()) {
                    lines = List.of("");
                }
                float ly = y + 1;
                for (String ln : lines) {
                    show(cs, font, 10, INK, cx, ly, ln);
                    ly -= ROW_LINE_H;
                }
            } else {
                show(cs, font, 10, INK, cx, y + 1, truncate(font, 10, safe(vals[i]), cols[i] - 10));
            }
            cx += cols[i];
        }
        line(cs, x, dividerY, x + totalWidth(cols), dividerY, BORDER);
    }

    private float totalWidth(float[] cols) {
        float t = 0;
        for (float c : cols) {
            t += c;
        }
        return t;
    }

    private PDPage portraitPage(PDDocument doc) {
        PDPage p = new PDPage(new PDRectangle(PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight()));
        doc.addPage(p);
        return p;
    }

    private PDPage landscapePage(PDDocument doc) {
        PDPage p = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
        doc.addPage(p);
        return p;
    }

    private void applyWatermarks(PDDocument doc, PDType0Font font, AuditReportModel m) throws IOException {
        String text = m.getWatermarkText();
        if (font == null || text == null || text.isBlank()) {
            return;
        }
        int total = doc.getNumberOfPages();
        for (int i = 0; i < total; i++) {
            PDPage p = doc.getPage(i);
            try (PDPageContentStream cs = new PDPageContentStream(doc, p, PDPageContentStream.AppendMode.APPEND, true, true)) {
                cs.setNonStrokingColor(WM);
                cs.beginText();
                cs.setFont(font, 30);
                cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(24), 120, 150));
                String wm = supported(font, sanitize(text));
                if (!wm.isEmpty()) {
                    cs.showText(wm);
                }
                cs.endText();
            }
        }
    }

    private void drawFooters(PDDocument doc, PDType0Font font, AuditReportModel m) throws IOException {
        int total = doc.getNumberOfPages();
        String date = m.getGeneratedAt() == null ? "" : m.getGeneratedAt().format(D);
        for (int i = 0; i < total; i++) {
            PDPage p = doc.getPage(i);
            PDRectangle box = p.getMediaBox();
            try (PDPageContentStream cs = new PDPageContentStream(doc, p, PDPageContentStream.AppendMode.APPEND, true, true)) {
                float y = 26;
                line(cs, 40, y + 12, box.getWidth() - 40, y + 12, BORDER);
                show(cs, font, 9, MUTED, 40, y, "Digital Change Request");
                String center = "ออกรายงานเมื่อ " + date;
                show(cs, font, 9, MUTED, box.getWidth() / 2 - textWidth(font, 9, center) / 2, y, center);
                String page = "หน้า " + (i + 1) + " / " + total;
                show(cs, font, 9, MUTED, box.getWidth() - 40 - textWidth(font, 9, page), y, page);
            }
        }
    }

    private void line(PDPageContentStream cs, float x1, float y1, float x2, float y2, Color c) throws IOException {
        cs.setStrokingColor(c);
        cs.setLineWidth(0.7f);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    private void show(PDPageContentStream cs, PDType0Font font, float size, float x, float y, String text) throws IOException {
        show(cs, font, size, INK, x, y, text);
    }

    private void show(PDPageContentStream cs, PDType0Font font, float size, Color color, float x, float y, String text) throws IOException {
        if (text == null || text.isEmpty() || font == null) {
            return;
        }
        try {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(color);
            cs.newLineAtOffset(x, y);
            cs.showText(supported(font, sanitize(text)));
            cs.endText();
        } catch (Exception ex) {
            // อักขระที่ฟอนต์ไม่รองรับ (หรือข้อความผิดพลาด) — ข้ามเพื่อไม่ให้ export ล้มเหลว
            try {
                cs.endText();
            } catch (Exception ignored) {
                // ignore
            }
        }
    }

    /** แทนอักขระที่ฟอนต์ไม่มี glyph ด้วย '?' เพื่อไม่ให้ showText โยน exception แล้วทำ content stream พัง */
    private String supported(PDType0Font font, String s) {
        if (font == null || s == null || s.isEmpty()) {
            return s;
        }
        java.util.Set<Integer> okSet = supportedCache.computeIfAbsent(font, f -> new java.util.HashSet<>());
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (okSet.contains(cp)) {
                sb.appendCodePoint(cp);
            } else if (okSet.contains(-cp)) {
                sb.append('?');
            } else {
                try {
                    font.getStringWidth(new String(Character.toChars(cp)));
                    okSet.add(cp);
                    sb.appendCodePoint(cp);
                } catch (Exception ex) {
                    okSet.add(-cp);
                    sb.append('?');
                }
            }
        }
        return sb.toString();
    }

    /* ============================== TEXT UTIL ============================== */

    private float textWidth(PDType0Font font, float size, String text) {
        if (font == null || text == null) {
            return 0;
        }
        try {
            return font.getStringWidth(supported(font, sanitize(text))) / 1000f * size;
        } catch (Exception e) {
            return text.length() * size * 0.5f;
        }
    }

    private String truncate(PDType0Font font, float size, String text, float maxW) {
        if (text == null) {
            return "";
        }
        if (textWidth(font, size, text) <= maxW) {
            return text;
        }
        String ell = "…";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (textWidth(font, size, sb.toString() + text.charAt(i) + ell) > maxW) {
                break;
            }
            sb.append(text.charAt(i));
        }
        return sb + ell;
    }

    private List<String> wrap(PDType0Font font, float size, String text, float maxW) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        BreakIterator bi = BreakIterator.getLineInstance(TH);
        bi.setText(text);
        int start = bi.first();
        StringBuilder line = new StringBuilder();
        for (int end = bi.next(); end != BreakIterator.DONE; start = end, end = bi.next()) {
            String token = text.substring(start, end);
            if (textWidth(font, size, line.toString() + token) > maxW && line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(token);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    private String sanitize(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            // ตัด control (C0) และ C1 (0x7F–0x9F) ซึ่งมักเกิดจากข้อความ encoding ผิด (mojibake)
            boolean drop = Character.isISOControl(c) || (c >= 0x7F && c <= 0x9F) || c == 0xFFFE || c == 0xFFFF;
            if (!drop) {
                sb.append(c);
            }
            i++;
        }
        return sb.toString();
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String delta(long cur, long prev) {
        if (prev == 0) {
            return "";
        }
        long d = cur - prev;
        long pct = Math.round((double) d / prev * 100);
        return " (" + (d > 0 ? "+" : "") + pct + "%)";
    }

    private String statusLabel(ChangeStatus s) {
        if (s == null) {
            return "—";
        }
        return switch (s) {
            case DRAFT -> "ร่าง";
            case SUBMITTED -> "ส่งคำขอแล้ว";
            case SCREENING -> "กำลังจัดประเภท";
            case PENDING_REVIEW -> "รอทบทวนผลวิเคราะห์";
            case PENDING_APPROVAL -> "รอการอนุมัติ";
            case APPROVED -> "อนุมัติแล้ว";
            case REJECTED -> "ไม่อนุมัติ";
            case IN_PROGRESS -> "กำลังดำเนินการ";
            case EXECUTION_FAILED -> "ดำเนินการไม่สำเร็จ";
            case MONITORING -> "เฝ้าระวังผลกระทบ";
            case CLOSED_SUCCESS -> "ปิดสำเร็จ";
            case CLOSED_FAILED -> "ยุติโดยไม่สำเร็จ";
            case CANCELLED -> "ยกเลิก";
            // Major (ISMS-3FM-011)
            case CAB_MEETING_SCHEDULED -> "กำหนดประชุม CAB";
            case CAB_ANALYZING -> "ประชุม CAB วิเคราะห์ผลกระทบ";
            case PLAN_PREPARATION -> "จัดทำ/ปรับแผน";
            case CAB_REVIEW -> "รอ CAB พิจารณาแผน";
            case IMPLEMENTING -> "กำลังดำเนินการ (Major)";
            case ROLLED_BACK -> "กู้คืนระบบแล้ว รอปรับแผน";
            case AWAITING_CAB_ACK -> "รอ CAB รับทราบผล";
            // Emergency (ISMS 2569-V1.0)
            case EMERGENCY_ASSIGNED -> "กำหนดผู้รับผิดชอบ (Emergency)";
            case AWAITING_ACK -> "รอ Service Owner รับทราบ";
        };
    }

    private AuditSummaryDtoView view(AuditReportModel m) {
        AuditSummaryDtoView v = new AuditSummaryDtoView();
        if (m.getSummary() != null) {
            v.total = m.getSummary().getTotal();
            v.draft = m.getSummary().getDraft();
            v.inProgress = m.getSummary().getInProgress();
            v.closedSuccess = m.getSummary().getClosedSuccess();
            v.failed = m.getSummary().getClosedFailed() + m.getSummary().getRejected() + m.getSummary().getCancelled();
        }
        return v;
    }

    private static final class AuditSummaryDtoView {
        long total;
        long draft;
        long inProgress;
        long closedSuccess;
        long failed;
    }

    /* ============================== FONT LOAD ============================== */

    private PDType0Font loadFont(PDDocument doc, String primary, List<String> fallbacks) throws IOException {
        List<String> candidates = new ArrayList<>();
        candidates.add(primary);
        candidates.addAll(fallbacks);
        StringBuilder failures = new StringBuilder();
        for (String location : candidates) {
            try {
                return PDType0Font.load(doc, new ByteArrayInputStream(resourceBytes(location)));
            } catch (Exception ex) {
                failures.append("\n  - ").append(location).append(" : ").append(ex.getMessage());
            }
        }
        throw new IllegalStateException("ไม่พบฟอนต์สำหรับรายงาน PDF:" + failures);
    }

    private PDType0Font loadFontOptional(PDDocument doc, String primary, List<String> fallbacks) {
        try {
            return loadFont(doc, primary, fallbacks);
        } catch (Exception ex) {
            return null;
        }
    }

    private byte[] resourceBytes(String location) throws IOException {
        try (InputStream in = open(location)) {
            return in.readAllBytes();
        }
    }

    private InputStream open(String location) throws IOException {
        if (location == null) {
            throw new IOException("location is null");
        }
        if (location.startsWith("classpath:")) {
            String path = location.substring("classpath:".length());
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            InputStream in = cl.getResourceAsStream(path.startsWith("/") ? path.substring(1) : path);
            if (in == null) {
                throw new IOException("ไม่พบไฟล์ใน classpath: " + path);
            }
            return in;
        }
        return new java.io.FileInputStream(location);
    }
}