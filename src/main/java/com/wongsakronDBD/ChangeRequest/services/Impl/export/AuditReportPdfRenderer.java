package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * สร้าง "รายงานสรุปการเปลี่ยนแปลงระบบ (Change Request)" สำหรับผู้บริหาร (PDFBox)
 * - หน้าปก / Executive Summary / กราฟ (วาดเอง) / ตารางรายละเอียดจัดกลุ่มตามระบบ
 * - ใช้ฟอนต์ไทย THSarabunNew (embed) + โทนสีม่วง/indigo ของระบบ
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
    private static final Color EMERALD = new Color(0x10, 0xB9, 0x81);
    private static final Color AMBER = new Color(0xF5, 0x9E, 0x0B);
    private static final Color ROSE = new Color(0xE1, 0x1D, 0x48);
    private static final Color CYAN = new Color(0x08, 0x91, 0xB2);

    private static final int MAX_TABLE_ROWS = 300;

    // ---- Font size scale (สม่ำเสมอทั้งเอกสาร) ----
    private static final float S_TITLE = 28f;   // ชื่อรายงาน (หน้าปก)
    private static final float S_H1 = 20f;      // ชื่อหน้า
    private static final float S_H2 = 14f;      // หัวข้อ section
    private static final float S_KPI = 26f;     // ตัวเลข KPI
    private static final float S_BODY = 11f;    // เนื้อหา
    private static final float S_SMALL = 9f;    // ตาราง/footer/meta

    private static final Color CHIP_BG = new Color(0xEE, 0xEA, 0xFE);
    private static final Color WM = new Color(0xEA, 0xED, 0xF6);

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

            coverPage(doc, font, bold, m);
            int summaryIdx = doc.getNumberOfPages();
            summaryPage(doc, font, bold, m);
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
            detailPages(doc, font, bold, m);

            if (m.isIncludeToc() && doc.getNumberOfPages() > 3) {
                insertToc(doc, font, bold, m, summaryIdx, peopleIdx, riskIdx, bottleneckIdx, trendIdx, detailIdx);
            }
            if (m.isIncludeWatermark()) {
                applyWatermarks(doc, font, m);
            }
            drawFooters(doc, font, m);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ PDF รายงานไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    /* ============================== PAGES ============================== */

    /** แทรกหน้าสารบัญที่ตำแหน่งหลังหน้าปก (index 1) — เลขหน้าแสดงเป็นเลขหลังแทรกแล้ว */
    private void insertToc(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m,
                           int summaryIdx, Integer peopleIdx, Integer riskIdx, Integer bottleneckIdx, Integer trendIdx, int detailIdx) throws IOException {
        PDPage toc = portraitPage(doc);
        PDRectangle box = toc.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, toc)) {
            show(cs, bold, S_H1, INDIGO, margin, y, "สารบัญ (Table of Contents)");
            y -= 12;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 34;

            List<String[]> entries = new ArrayList<>();
            entries.add(new String[]{"บทสรุปผู้บริหาร (Executive Summary)", String.valueOf(summaryIdx + 2)});
            if (peopleIdx != null) {
                entries.add(new String[]{"ผู้มีส่วนร่วมมากที่สุด (Requesters / Assignees)", String.valueOf(peopleIdx + 2)});
            }
            if (riskIdx != null) {
                entries.add(new String[]{"ความเสี่ยง & การกู้คืนระบบ (Risk & Rollback)", String.valueOf(riskIdx + 2)});
            }
            if (bottleneckIdx != null) {
                entries.add(new String[]{"คอขวดของกระบวนการ (Bottleneck)", String.valueOf(bottleneckIdx + 2)});
            }
            if (trendIdx != null) {
                entries.add(new String[]{"แนวโน้ม & ความถี่รายวัน", String.valueOf(trendIdx + 2)});
            }
            entries.add(new String[]{"รายละเอียดคำร้องทั้งหมด", String.valueOf(detailIdx + 2)});

            for (String[] e : entries) {
                show(cs, font, S_BODY, INK, margin, y, e[0]);
                float tw = textWidth(font, S_BODY, e[0]);
                show(cs, font, S_BODY, MUTED, margin + tw + 6, y, "..................................................");
                show(cs, bold, S_BODY, INDIGO, w - margin - textWidth(bold, S_BODY, e[1]) - 4, y, e[1]);
                y -= 26;
            }
        }
        doc.getPages().insertBefore(doc.getPage(1), toc);
    }

    /** watermark จางๆ ทุกหน้า (มุมล่างซ้าย เอียงเล็กน้อย) */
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

    private void coverPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float h = box.getHeight();
        float margin = 56;

        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            // พื้นหลังส่วนหัว (แบรนด์)
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(0, h - 210, w, 210);
            cs.fill();
            cs.setNonStrokingColor(BRAND);
            cs.addRect(0, h - 218, w, 8);
            cs.fill();

            // โลโก้ (ถ้ามี) + ชื่อระบบ
            if (!drawLogo(doc, cs, m, margin, h - 96, 40)) {
                cs.setNonStrokingColor(Color.WHITE);
                cs.addRect(margin, h - 96, 40, 40);
                cs.fill();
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
            List<String> filterLines = wrap(font, 12, filterText, w - margin * 2 - 32);
            float boxH = 96 + filterLines.size() * 16;
            float boxY = h - 360 - boxH;
            roundedBox(cs, margin, boxY, w - margin * 2, boxH, 10, new Color(0xF7, 0xF8, 0xFE), BORDER);

            float ty = h - 386;
            show(cs, bold, 12, INDIGO, margin + 16, ty, "ช่วงเวลาที่ครอบคลุม");
            show(cs, font, 12, INK, margin + 170, ty, rangeText);
            ty -= 22;
            show(cs, bold, 12, INDIGO, margin + 16, ty, "วันที่ออกรายงาน");
            show(cs, font, 12, INK, margin + 170, ty, m.getGeneratedAt() == null ? "-" : m.getGeneratedAt().format(DT) + " น.");
            ty -= 22;
            show(cs, bold, 12, INDIGO, margin + 16, ty, "ตัวกรองที่ใช้");
            float fy = ty;
            for (String ln : filterLines) {
                show(cs, font, 12, MUTED, margin + 170, fy, ln);
                fy -= 16;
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
            show(cs, bold, S_H1, INDIGO, margin, y, "บทสรุปผู้บริหาร (Executive Summary)");
            y -= 12;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 26;

            // Executive narrative (bullet)
            if (m.getNarrative() != null && !m.getNarrative().isEmpty()) {
                show(cs, bold, S_BODY, INDIGO, margin, y, "สรุปผู้บริหารโดยย่อ");
                y -= 16;
                for (String line : m.getNarrative()) {
                    for (String wl : wrap(font, S_BODY, "- " + line, w - margin * 2)) {
                        show(cs, font, S_BODY, INK, margin, y, wl);
                        y -= 14;
                    }
                }
                y -= 12;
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
            y -= 12;

            // trend line (wrap + dynamic height)
            if (m.getSummary() != null && m.getSummary().getPrevFrom() != null) {
                String t = "แนวโน้มเทียบช่วงก่อนหน้า (" + m.getSummary().getPrevFrom().format(D) + " – " + m.getSummary().getPrevTo().format(D) + "): "
                        + m.getSummary().getPrevTotal() + " รายการ" + delta(m.getSummary().getTotal(), m.getSummary().getPrevTotal());
                List<String> lines = wrap(font, 12, t, w - margin * 2);
                for (String ln : lines) {
                    show(cs, font, 12, MUTED, margin, y, ln);
                    y -= 16;
                }
                y -= 8;
            }

            // status distribution (donut) + legend
            sectionTitle(cs, bold, margin, y, w - margin * 2, "สัดส่วนตามสถานะ");
            y -= 26;
            donutChart(cs, font, bold, margin, y, w - margin * 2, v);
            y -= 176;

            // cross-tab: urgency x impact
            sectionTitle(cs, bold, margin, y, w - margin * 2, "สรุปตามความเร่งด่วน × ระดับผลกระทบ");
            y -= 26;
            y = urgencyImpactTable(cs, font, bold, margin, y, m);

            // top systems (dynamic: ขึ้นหน้าใหม่ถ้าที่ไม่พอ)
            float barsNeeded = 30 + Math.min(5, Math.max(1, m.getTopSystems() == null ? 0 : m.getTopSystems().size())) * 24f + 10;
            if (y - barsNeeded < bottom) {
                cs.close();
                page = portraitPage(doc);
                box = page.getMediaBox();
                cs = new PDPageContentStream(doc, page);
                y = box.getHeight() - 70;
            }
            sectionTitle(cs, bold, margin, y, w - margin * 2, "ระบบที่มีการเปลี่ยนแปลงมากที่สุด (Top 5)");
            y -= 26;
            horizontalBars(cs, font, bold, margin, y, w - margin * 2, m.getTopSystems(), 5);
        } finally {
            cs.close();
        }
    }

    private void trendPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;

        List<AuditReportModel.MonthBucket> buckets = m.getMonths();
        boolean quarterly = buckets != null && buckets.size() > 12;
        if (quarterly) {
            buckets = aggregateQuarters(buckets);
        }

        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            show(cs, bold, S_H1, INDIGO, margin, y, quarterly ? "แนวโน้มจำนวน CR ต่อไตรมาส" : "แนวโน้มจำนวน CR ต่อเดือน");
            y -= 12;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 30;
            if (m.isIncludePrevCompare() && m.getPrevMonths() != null && !m.getPrevMonths().isEmpty()) {
                groupedBars(cs, font, bold, margin, 140, w - margin * 2, y - 140, buckets, m.getPrevMonths());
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
                show(cs, bold, S_H1, INDIGO, margin, hy, "ความถี่การยื่นคำขอรายวัน (Heatmap)");
                hy -= 12;
                line(cs, margin, hy, hw - margin, hy, BORDER);
                hy -= 30;
                heatmapGrid(cs, font, bold, margin, hy, hw - margin * 2, m.getHeatmap());
            }
        }
    }

    /** กราฟแท่งคู่ เทียบช่วงนี้ (INDIGO) กับช่วงก่อนหน้า (CYAN) */
    private void groupedBars(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float bottom, float w, float height,
                             List<AuditReportModel.MonthBucket> cur, List<AuditReportModel.MonthBucket> prev) throws IOException {
        Map<String, Long> curMap = new LinkedHashMap<>();
        for (AuditReportModel.MonthBucket b : cur) {
            curMap.put(b.getLabel(), b.getCount());
        }
        Map<String, Long> prevMap = new LinkedHashMap<>();
        for (AuditReportModel.MonthBucket b : prev) {
            prevMap.put(b.getLabel(), b.getCount());
        }
        List<String> labels = new ArrayList<>(curMap.keySet());
        for (String l : prevMap.keySet()) {
            if (!labels.contains(l)) {
                labels.add(l);
            }
        }
        long max = 1;
        for (String l : labels) {
            max = Math.max(max, Math.max(curMap.getOrDefault(l, 0L), prevMap.getOrDefault(l, 0L)));
        }
        float slot = w / Math.max(1, labels.size());
        float barW = Math.min(20, slot * 0.32f);
        cs.setNonStrokingColor(BORDER);
        cs.addRect(x, bottom, w, 0.8f);
        cs.fill();
        int i = 0;
        for (String l : labels) {
            float cH = height * curMap.getOrDefault(l, 0L) / max;
            float pH = height * prevMap.getOrDefault(l, 0L) / max;
            float cxx = x + i * slot + slot / 2 - barW - 1;
            float pxx = x + i * slot + slot / 2 + 1;
            cs.setNonStrokingColor(prevMap.containsKey(l) ? CYAN : LIGHT);
            cs.addRect(pxx, bottom, barW, pH);
            cs.fill();
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(cxx, bottom, barW, cH);
            cs.fill();
            show(cs, font, S_SMALL, MUTED, x + i * slot + slot / 2 - textWidth(font, S_SMALL, l) / 2, bottom - 14, l);
            i++;
        }
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, bottom - 34, 10, 10);
        cs.fill();
        show(cs, font, S_SMALL, MUTED, x + 14, bottom - 33, "ช่วงที่เลือก");
        cs.setNonStrokingColor(CYAN);
        cs.addRect(x + 110, bottom - 34, 10, 10);
        cs.fill();
        show(cs, font, S_SMALL, MUTED, x + 124, bottom - 33, "ช่วงก่อนหน้า");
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
            show(cs, bold, S_H1, INDIGO, margin, y, "ผู้มีส่วนร่วมมากที่สุด");
            y -= 12;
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

    private void detailPages(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        List<AuditItemDto> items = m.getItems() == null ? List.of() : m.getItems();
        if (items.isEmpty()) {
            PDPage page = landscapePage(doc);
            PDRectangle box = page.getMediaBox();
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                show(cs, bold, 18, INDIGO, 40, box.getHeight() - 60, "รายละเอียดคำร้อง");
                show(cs, font, 12, MUTED, 40, box.getHeight() - 90, "ไม่พบรายการตามตัวกรอง");
            }
            return;
        }

        // group by system (preserve order)
        Map<String, List<AuditItemDto>> groups = new LinkedHashMap<>();
        for (AuditItemDto it : items) {
            groups.computeIfAbsent(it.getSystemName() == null ? "ไม่ระบุระบบ" : it.getSystemName(), k -> new ArrayList<>()).add(it);
        }

        float[] cols = {92, 210, 120, 86, 74, 74, 92, 60};
        String[] heads = {"เลขที่คำขอ", "หัวข้อ", "ระบบ", "สถานะ", "วันที่สร้าง", "วันที่ปิด", "ผู้ยื่นคำขอ", "ผู้รับผิดชอบ"};

        PDPage page = landscapePage(doc);
        PDRectangle box = page.getMediaBox();
        float margin = 36;
        float rowH = 17;
        float y = box.getHeight() - 60;

        PDPageContentStream cs = new PDPageContentStream(doc, page);
        try {
            show(cs, bold, 18, INDIGO, margin, y, "รายละเอียดคำร้องทั้งหมด (จัดกลุ่มตามระบบ)");
            y -= 26;
            tableHeader(cs, bold, margin, y, cols, heads);
            y -= rowH;

            int shown = 0;
            for (Map.Entry<String, List<AuditItemDto>> g : groups.entrySet()) {
                // group header row
                if (y < margin + rowH * 2) {
                    cs.close();
                    page = landscapePage(doc);
                    box = page.getMediaBox();
                    cs = new PDPageContentStream(doc, page);
                    y = box.getHeight() - 60;
                    tableHeader(cs, bold, margin, y, cols, heads);
                    y -= rowH;
                }
                groupHeader(cs, bold, margin, y, cols, safe(g.getKey()) + "  (" + g.getValue().size() + " รายการ)");
                y -= rowH;

                boolean rowAlt = false;
                for (AuditItemDto it : g.getValue()) {
                    if (shown >= MAX_TABLE_ROWS) {
                        break;
                    }
                    if (y < margin + rowH) {
                        cs.close();
                        page = landscapePage(doc);
                        box = page.getMediaBox();
                        cs = new PDPageContentStream(doc, page);
                        y = box.getHeight() - 60;
                        tableHeader(cs, bold, margin, y, cols, heads);
                        y -= rowH;
                        // หัวกลุ่มซ้ำ + (ต่อ) เมื่อตัดขึ้นหน้าใหม่กลางกลุ่มเดิม
                        groupHeader(cs, bold, margin, y, cols, safe(g.getKey()) + "  (ต่อ)");
                        y -= rowH;
                        rowAlt = false;
                    }
                    tableRow(cs, font, margin, y, cols, new String[]{
                            safe(it.getChangeCode()), safe(it.getTitle()), safe(it.getSystemName()),
                            statusLabel(it.getStatus()), it.getCreatedAt() != null ? D.format(it.getCreatedAt().toLocalDate()) : "—",
                            it.getClosedAt() != null ? D.format(it.getClosedAt().toLocalDate()) : "—",
                            safe(it.getRequesterName()), String.join(", ", it.getAssigneeNames() == null ? List.of() : it.getAssigneeNames())
                    }, rowAlt);
                    rowAlt = !rowAlt;
                    y -= rowH;
                    shown++;
                }
                if (shown >= MAX_TABLE_ROWS) {
                    break;
                }
            }

            if (m.getTruncatedCount() > 0) {
                y -= 6;
                show(cs, font, 11, ROSE, margin, y, "หมายเหตุ: แสดง " + MAX_TABLE_ROWS + " รายการแรก — ดูรายละเอียดทั้งหมดได้ในไฟล์ Excel");
            }
        } finally {
            cs.close();
        }
    }

    private void groupHeader(PDPageContentStream cs, PDType0Font bold, float margin, float y, float[] cols, String label) throws IOException {
        cs.setNonStrokingColor(LIGHT);
        cs.addRect(margin, y - 4, totalWidth(cols), 17);
        cs.fill();
        show(cs, bold, 11, INDIGO, margin + 6, y + 1, label);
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

    private void kpiText(PDPageContentStream cs, PDType0Font font, PDType0Font bold, float x, float y, float w, float h,
                         String label, String value, Color accent, Integer trendPct) throws IOException {
        cs.setNonStrokingColor(new Color(0xFB, 0xFC, 0xFE));
        cs.addRect(x, y - h, w, h);
        cs.fill();
        cs.setStrokingColor(BORDER);
        cs.setLineWidth(0.8f);
        cs.addRect(x, y - h, w, h);
        cs.stroke();
        cs.setNonStrokingColor(accent);
        cs.addRect(x, y - 4, w, 4);
        cs.fill();
        cs.addRect(x, y - h, 4, h);
        cs.fill();
        show(cs, font, S_BODY, MUTED, x + 14, y - 20, label);
        float vx = x + 14;
        float vy = y - 54;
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
        float chipW = tw + 22;
        float chipH = 20;
        cs.setNonStrokingColor(CHIP_BG);
        cs.addRect(x, y - 4, chipW, chipH);
        cs.fill();
        cs.setNonStrokingColor(BRAND);
        cs.addRect(x, y - 4, 3, chipH);
        cs.fill();
        show(cs, bold, S_H2, INDIGO, x + 11, y + 2, text);
        line(cs, x + chipW + 10, y + 6, x + w, y + 6, BORDER);
    }

    private void roundedBox(PDPageContentStream cs, float x, float y, float w, float h, float r, Color fill, Color border) throws IOException {
        cs.setNonStrokingColor(fill);
        cs.addRect(x, y, w, h);
        cs.fill();
        cs.setStrokingColor(border);
        cs.setLineWidth(0.9f);
        cs.addRect(x, y, w, h);
        cs.stroke();
    }

    /** หน้าคอขวดของกระบวนการ (Bottleneck) — แท่งแนวนอนเรียงมาก→น้อย */
    private void bottleneckPage(PDDocument doc, PDType0Font font, PDType0Font bold, AuditReportModel m) throws IOException {
        PDPage page = portraitPage(doc);
        PDRectangle box = page.getMediaBox();
        float w = box.getWidth();
        float margin = 56;
        float y = box.getHeight() - 70;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            show(cs, bold, S_H1, INDIGO, margin, y, "คอขวดของกระบวนการ (Bottleneck Analysis)");
            y -= 12;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 22;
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
            cs.setNonStrokingColor(i == 0 ? ROSE : BRAND);
            cs.addRect(x + labelW, by, bw, barH);
            cs.fill();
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
            show(cs, bold, S_H1, INDIGO, margin, y, "ความเสี่ยง & การกู้คืนระบบ");
            y -= 12;
            line(cs, margin, y, w - margin, y, BORDER);
            y -= 26;

            if (m.getRiskSystems() != null && !m.getRiskSystems().isEmpty()) {
                sectionTitle(cs, bold, margin, y, w - margin * 2, "Top Risk Systems (อัตรายุติ/ไม่สำเร็จสูงสุด)");
                y -= 26;
                y = riskTable(cs, font, bold, margin, y, m.getRiskSystems());
                y -= 18;
            }

            if (m.getRollbackTotal() > 0) {
                sectionTitle(cs, bold, margin, y, w - margin * 2, "Rollback Summary");
                y -= 26;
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
        float rowH = 20;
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
            cs.setNonStrokingColor(colors[i]);
            cs.addRect(lx, ly - 2, 10, 10);
            cs.fill();
            int pct = (int) Math.round(vals[i] * 100.0 / total);
            show(cs, font, S_BODY, INK, lx + 16, ly - 1, labels[i] + "  " + vals[i] + " (" + pct + "%)");
            ly -= 22;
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
        List<com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow> rows =
                m.getRows() == null ? List.of() : m.getRows();
        String[] impLabels = {"ต่ำ (LOW)", "ปานกลาง (MEDIUM)", "สูง (HIGH)"};
        String[] urgLabels = {"เร่งด่วน", "ไม่เร่งด่วน"};
        long[][] grid = new long[2][3];
        for (var r : rows) {
            int ri = r.getUrgency() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel.URGENT ? 0 : 1;
            int ci = r.getImpactLevel() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel.LOW ? 0
                    : r.getImpactLevel() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel.HIGH ? 2 : 1;
            grid[ri][ci]++;
        }
        float colW = 110;
        float firstW = 120;
        float rowH = 22;
        // header
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, firstW + colW * 3, rowH);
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
            cs.addRect(x, y - 4, firstW + colW * 3, rowH);
            cs.fill();
            show(cs, bold, 10, INK, x + 6, y + 2, urgLabels[r]);
            cx = x + firstW;
            for (int c = 0; c < 3; c++) {
                show(cs, font, 10, INK, cx + 6, y + 2, String.valueOf(grid[r][c]));
                cx += colW;
            }
            line(cs, x, y - 4, x + firstW + colW * 3, y - 4, BORDER);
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
            cs.setNonStrokingColor(BRAND);
            cs.addRect(x + labelW, by, bw, barH);
            cs.fill();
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
        // gridline แนวนอน 3 เส้น + ป้ายค่า
        for (int g = 1; g <= 3; g++) {
            float gy = bottom + height * g / 4f;
            float val = max * g / 4f;
            line(cs, x, gy, x + w, gy, new Color(0xEE, 0xF2, 0xF7));
            show(cs, font, 8, MUTED, x - 26, gy - 3, String.valueOf(Math.round(val)));
        }
        cs.setNonStrokingColor(BORDER);
        cs.addRect(x, bottom, w, 0.8f);
        cs.fill();

        int n = months.size();
        float slot = w / n;
        float barW = Math.min(48, slot * 0.6f);
        for (int i = 0; i < n; i++) {
            AuditReportModel.MonthBucket b = months.get(i);
            float bh = height * b.getCount() / Math.max(1, max);
            float bx = x + i * slot + (slot - barW) / 2;
            cs.setNonStrokingColor(INDIGO);
            cs.addRect(bx, bottom, barW, bh);
            cs.fill();
            // ป้ายตัวเลข: วาดในแท่งถ้าใกล้ขอบบนเกิน
            float labelY = bottom + bh + 4;
            if (labelY > bottom + height - 10) {
                labelY = bottom + bh - 12;
                show(cs, bold, 10, Color.WHITE, bx, labelY, String.valueOf(b.getCount()));
            } else {
                show(cs, bold, 10, INDIGO, bx, labelY, String.valueOf(b.getCount()));
            }
            show(cs, font, 9, MUTED, bx + barW / 2 - textWidth(font, 9, b.getLabel()) / 2, bottom - 14, b.getLabel());
        }
    }

    private void tableHeader(PDPageContentStream cs, PDType0Font bold, float x, float y, float[] cols, String[] heads) throws IOException {
        cs.setNonStrokingColor(INDIGO);
        cs.addRect(x, y - 4, totalWidth(cols), 20);
        cs.fill();
        float cx = x + 6;
        for (int i = 0; i < heads.length; i++) {
            show(cs, bold, 10, Color.WHITE, cx, y + 1, heads[i]);
            cx += cols[i];
        }
    }

    private void tableRow(PDPageContentStream cs, PDType0Font font, float x, float y, float[] cols, String[] vals, boolean alt) throws IOException {
        if (alt) {
            cs.setNonStrokingColor(new Color(0xFA, 0xFB, 0xFD));
            cs.addRect(x, y - 4, totalWidth(cols), 20);
            cs.fill();
        }
        float cx = x + 6;
        for (int i = 0; i < vals.length; i++) {
            show(cs, font, 10, INK, cx, y + 1, truncate(font, 10, safe(vals[i]), cols[i] - 10));
            cx += cols[i];
        }
        line(cs, x, y - 4, x + totalWidth(cols), y - 4, BORDER);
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

    private void drawWrapped(PDPageContentStream cs, PDType0Font font, float size, Color color, float x, float y, float maxW, String text) throws IOException {
        float cy = y;
        for (String ln : wrap(font, size, text, maxW)) {
            show(cs, font, size, color, x, cy, ln);
            cy -= (size + 3);
        }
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
