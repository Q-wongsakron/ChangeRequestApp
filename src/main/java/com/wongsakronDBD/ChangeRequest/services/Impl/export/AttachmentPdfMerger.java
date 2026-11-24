package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * รวมไฟล์แนบต่อท้าย PDF ฟอร์มหลัก (ISMS-3FM-011)
 * - ต่อท้ายด้วยหน้าคั่น + ไฟล์ของแต่ละหมวด (ตามลําดับที่กําหนด) — ไม่มีหน้าสารบัญ
 * - รองรับ PDF (merge), รูปภาพ (PNG/JPG -> หน้าใหม่), Word/Excel (แปลงผ่าน LibreOffice)
 * - ไฟล์ที่แปลง/รวมไม่ได้ -> แทรกหน้าคั่นแจ้งแทน (ไม่ทําให้ export ล้ม)
 */
@Component
public class AttachmentPdfMerger {

    private static final Logger log = LoggerFactory.getLogger(AttachmentPdfMerger.class);

    private static final Color BRAND = new Color(0x7C, 0x3A, 0xED);
    private static final Color INDIGO = new Color(0x4F, 0x46, 0xE5);
    private static final Color INK = new Color(0x1E, 0x29, 0x3B);
    private static final Color MUTED = new Color(0x64, 0x74, 0x8B);
    private static final Color BORDER = new Color(0xE2, 0xE8, 0xF0);
    private static final Color LIGHT = new Color(0xF1, 0xF5, 0xF9);

    private final DocumentToPdfConverter converter;
    private final String regularFontLocation;
    private final String boldFontLocation;

    @Value("${app.export.attach.max-files:50}")
    private int maxFiles = 50;
    @Value("${app.export.attach.max-total-mb:50}")
    private long maxTotalMb = 50;
    @Value("${app.export.image.max-dimension:2000}")
    private int imageMaxDim = 2000;

    public AttachmentPdfMerger(DocumentToPdfConverter converter,
                               @Value("${app.export.font:classpath:fonts/THSarabunNew.ttf}") String regularFontLocation,
                               @Value("${app.export.font-bold:classpath:fonts/THSarabunNew-Bold.ttf}") String boldFontLocation) {
        this.converter = converter;
        this.regularFontLocation = regularFontLocation;
        this.boldFontLocation = boldFontLocation;
    }

    public record Item(String fileName, byte[] content) {
    }

    public record Group(String label, List<Item> items) {
    }

    /** รวมไฟล์แนบต่อท้าย (คืนฟอร์มหลักเดิมถ้าไม่มีไฟล์แนบ) */
    public byte[] merge(byte[] mainPdf, List<Group> groups, String crCode, String systemName) {
        if (mainPdf == null) {
            return null;
        }
        List<Group> withItems = new ArrayList<>();
        if (groups != null) {
            for (Group g : groups) {
                if (g != null && g.items() != null && !g.items().isEmpty()) {
                    withItems.add(g);
                }
            }
        }
        if (withItems.isEmpty()) {
            return mainPdf;
        }

        try (PDDocument doc = Loader.loadPDF(mainPdf)) {
            PDType0Font font = loadFont(doc, regularFontLocation, List.of("classpath:fonts/THSarabunNew.ttf", "classpath:fonts/Sarabun-Regular.ttf"));
            PDType0Font bold = loadFontOptional(doc, boldFontLocation, List.of("classpath:fonts/THSarabunNew-Bold.ttf", "classpath:fonts/Sarabun-Bold.ttf"));
            if (bold == null) {
                bold = font;
            }

            long totalBytes = 0;
            long maxBytes = maxTotalMb * 1024L * 1024L;
            int processed = 0;

            for (Group g : withItems) {
                for (Item it : g.items()) {
                    if (processed >= maxFiles || totalBytes >= maxBytes) {
                        addNotePage(doc, font, bold, g.label(),
                                "ไฟล์ถูกข้ามเนื่องจากจำนวน/ขนาดรวมเกินกำหนด (" + maxFiles + " ไฟล์ หรือ " + maxTotalMb + " MB)");
                        break;
                    }
                    totalBytes += it.content() == null ? 0 : it.content().length;
                    processed++;
                    appendItem(doc, font, bold, it, g.label());
                }
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (Exception ex) {
            log.error("รวมไฟล์แนบต่อท้ายไม่สำเร็จ: {}", ex.getMessage(), ex);
            return mainPdf;
        }
    }

    /* ---------- append per item ---------- */

    private void appendItem(PDDocument doc, PDType0Font font, PDType0Font bold, Item it, String groupLabel) {
        String ext = extOf(it.fileName());
        try {
            switch (ext) {
                case "pdf" -> appendPdf(doc, it.content());
                case "png", "jpg", "jpeg" -> appendImagePage(doc, it.content());
                case "docx", "xlsx" -> {
                    byte[] converted = converter.convertToPdf(it.content(), it.fileName());
                    if (converted != null) {
                        appendPdf(doc, converted);
                    } else {
                        addNotePage(doc, font, bold, groupLabel,
                                "ไม่สามารถแปลงไฟล์ Word/Excel นี้ได้: " + it.fileName()
                                        + " - กรุณาดาวน์โหลดแยกจากหน้ารายละเอียดคำขอ");
                    }
                }
                default -> addNotePage(doc, font, bold, groupLabel,
                        "ไฟล์แนบประเภทนี้ไม่สามารถรวมใน PDF ได้: " + it.fileName()
                                + " - กรุณาดาวน์โหลดแยกจากหน้ารายละเอียดคำขอ");
            }
        } catch (Exception ex) {
            log.error("แนบไฟล์ '{}' ไม่สำเร็จ: {}", it.fileName(), ex.getMessage(), ex);
            try {
                addNotePage(doc, font, bold, groupLabel, "ไม่สามารถแนบไฟล์นี้ได้: " + it.fileName());
            } catch (IOException ignore) {
                // ignore
            }
        }
    }

    private void appendPdf(PDDocument doc, byte[] pdfBytes) throws IOException {
        if (pdfBytes == null || pdfBytes.length == 0) {
            return;
        }
        try (PDDocument src = Loader.loadPDF(pdfBytes)) {
            for (PDPage page : src.getPages()) {
                doc.importPage(page);
            }
        }
    }

    private void appendImagePage(PDDocument doc, byte[] imageBytes) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(imageBytes));
        if (img == null) {
            throw new IOException("อ่านรูปภาพไม่ได้");
        }
        BufferedImage use = img;
        if (imageMaxDim > 0 && Math.max(img.getWidth(), img.getHeight()) > imageMaxDim) {
            use = downscale(img, imageMaxDim);
        }
        PDImageXObject pdImg = LosslessFactory.createFromImage(doc, use);

        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);
        PDRectangle box = page.getMediaBox();
        float margin = 36;
        float maxW = box.getWidth() - margin * 2;
        float maxH = box.getHeight() - margin * 2;
        float ratio = Math.min(maxW / use.getWidth(), maxH / use.getHeight());
        float w = use.getWidth() * ratio;
        float h = use.getHeight() * ratio;
        float x = (box.getWidth() - w) / 2;
        float y = (box.getHeight() - h) / 2;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            cs.drawImage(pdImg, x, y, w, h);
        }
    }

    private BufferedImage downscale(BufferedImage src, int maxDim) {
        double scale = (double) maxDim / Math.max(src.getWidth(), src.getHeight());
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = dst.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    /* ---------- pages ---------- */

    private void addNotePage(PDDocument doc, PDType0Font font, PDType0Font bold, String groupLabel, String message) throws IOException {
        PDPage page = new PDPage(PDRectangle.A4);
        doc.addPage(page);
        PDRectangle box = page.getMediaBox();
        float margin = 56;
        float y = box.getHeight() - 150;
        try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
            cs.setNonStrokingColor(LIGHT);
            cs.addRect(margin, y - 90, box.getWidth() - margin * 2, 120);
            cs.fill();
            show(cs, bold, 14, INDIGO, margin + 16, y, groupLabel);
            float ty = y - 26;
            for (String ln : wrap(font, 12, "[!] " + message, box.getWidth() - margin * 2 - 32)) {
                show(cs, font, 12, INK, margin + 16, ty, ln);
                ty -= 18;
            }
        }
    }

    /* ---------- text helpers ---------- */

    private void show(PDPageContentStream cs, PDType0Font font, float size, Color color, float x, float y, String text) throws IOException {
        if (text == null || text.isEmpty() || font == null) {
            return;
        }
        try {
            cs.beginText();
            cs.setFont(font, size);
            cs.setNonStrokingColor(color);
            cs.newLineAtOffset(x, y);
            cs.showText(sanitize(text));
            cs.endText();
        } catch (Exception ex) {
            try {
                cs.endText();
            } catch (Exception ignored) {
                // ignore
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

    private List<String> wrap(PDType0Font font, float size, String text, float maxW) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || font == null) {
            return lines;
        }
        java.text.BreakIterator bi = java.text.BreakIterator.getLineInstance(java.util.Locale.forLanguageTag("th-TH"));
        int start = bi.first();
        StringBuilder line = new StringBuilder();
        for (int end = bi.next(); end != java.text.BreakIterator.DONE; start = end, end = bi.next()) {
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

    private float textWidth(PDType0Font font, float size, String text) {
        if (font == null || text == null) {
            return 0;
        }
        try {
            return font.getStringWidth(sanitize(text)) / 1000f * size;
        } catch (Exception e) {
            return text.length() * size * 0.5f;
        }
    }

    private String sanitize(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean drop = Character.isISOControl(c) || (c >= 0x7F && c <= 0x9F) || c == 0xFFFE || c == 0xFFFF;
            if (!drop) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String extOf(String name) {
        if (name == null) {
            return "";
        }
        int i = name.lastIndexOf('.');
        return i >= 0 ? name.substring(i + 1).toLowerCase() : "";
    }

    /* ---------- fonts ---------- */

    private PDType0Font loadFont(PDDocument doc, String primary, List<String> fallbacks) throws IOException {
        List<String> candidates = new ArrayList<>();
        candidates.add(primary);
        candidates.addAll(fallbacks);
        for (String location : candidates) {
            try (InputStream in = open(location)) {
                return PDType0Font.load(doc, new ByteArrayInputStream(in.readAllBytes()));
            } catch (Exception ignored) {
                // try next
            }
        }
        throw new IllegalStateException("ไม่พบฟอนต์สำหรับเอกสารแนบ");
    }

    private PDType0Font loadFontOptional(PDDocument doc, String primary, List<String> fallbacks) {
        try {
            return loadFont(doc, primary, fallbacks);
        } catch (Exception ex) {
            return null;
        }
    }

    private InputStream open(String location) throws IOException {
        if (location == null) {
            throw new IOException("location is null");
        }
        if (location.startsWith("classpath:")) {
            String path = location.substring("classpath:".length());
            InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path.startsWith("/") ? path.substring(1) : path);
            if (in == null) {
                throw new IOException("not found: " + path);
            }
            return in;
        }
        return new java.io.FileInputStream(location);
    }
}
