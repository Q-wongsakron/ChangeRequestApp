package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * สร้างไฟล์ตัวอย่างสำหรับทดสอบ "รวมไฟล์แนบต่อท้ายฟอร์ม ISMS" + ยืนยันผล
 * ผลลัพธ์:
 *  - target/attachment-samples/  : ไฟล์แนบตัวอย่าง (ให้อัปโหลดทดสอบจริง)
 *  - target/attachment-samples/CR-MERGED_SAMPLE.pdf : PDF ฟอร์ม+ไฟล์แนบที่รวมแล้ว
 */
class AttachmentMergeSampleTest {

    private final AttachmentPdfMerger merger = new AttachmentPdfMerger(
            new DocumentToPdfConverter(), // ไม่ได้ตั้ง soffice → docx/xlsx จะกลายเป็นหน้าคั่น (เดโม fallback)
            "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");

    @Test
    void mergeSampleWithMixedAttachments_andAssertStructure() throws Exception {
        Path dir = Paths.get("target", "attachment-samples");
        Files.createDirectories(dir);

        byte[] mainForm = simplePdf("Main Form ISMS-3FM-011 (sample)");
        byte[] requesterPdf = simplePdf("Requester attachment (sample PDF)");
        byte[] impactPng = samplePng();
        byte[] planDocx = sampleDocx();
        byte[] resultXlsx = sampleXlsx();
        byte[] notesZip = "PK\u0003\u0004 dummy-zip-content".getBytes();

        // เขียนไฟล์ตัวอย่างให้ผู้ใช้เอาไปอัปโหลดทดสอบจริง
        Files.write(dir.resolve("sample-01-requester.pdf"), requesterPdf);
        Files.write(dir.resolve("sample-02-impact.png"), impactPng);
        Files.write(dir.resolve("sample-03-plan.docx"), planDocx);
        Files.write(dir.resolve("sample-04-result.xlsx"), resultXlsx);
        Files.write(dir.resolve("sample-05-notes.zip"), notesZip);

        List<AttachmentPdfMerger.Group> groups = new ArrayList<>();
        groups.add(new AttachmentPdfMerger.Group("เอกสารแนบจาก Requester",
                List.of(new AttachmentPdfMerger.Item("sample-01-requester.pdf", requesterPdf))));
        groups.add(new AttachmentPdfMerger.Group("เอกสารประกอบการวิเคราะห์ผลกระทบ",
                List.of(new AttachmentPdfMerger.Item("sample-02-impact.png", impactPng))));
        groups.add(new AttachmentPdfMerger.Group("เอกสารแนบแผนการดำเนินการ",
                List.of(new AttachmentPdfMerger.Item("sample-03-plan.docx", planDocx))));
        // ตั้งใจไม่มีกลุ่ม "แผนการกู้คืน" → ต้องถูกข้าม (ไม่แทรกหน้าคั่นเปล่า)
        groups.add(new AttachmentPdfMerger.Group("เอกสารแนบผลการดำเนินงาน",
                List.of(new AttachmentPdfMerger.Item("sample-04-result.xlsx", resultXlsx))));
        groups.add(new AttachmentPdfMerger.Group("เอกสารผลการเฝ้าระวัง (Monitoring)",
                List.of(new AttachmentPdfMerger.Item("sample-05-notes.zip", notesZip))));

        byte[] merged = merger.merge(mainForm, groups, "CR-2026-0001", "ระบบทดสอบ");
        Path out = dir.resolve("CR-MERGED_SAMPLE.pdf");
        Files.write(out, merged);

        try (PDDocument doc = Loader.loadPDF(merged)) {
            // ไม่มี TOC/หน้าคั่นหมวด: main(1) + ไฟล์แนบ (pdf=1, image=1, docx/xlsx/zip=หน้าคั่นแจ้งอย่างละ 1) = 6
            assertThat(doc.getNumberOfPages()).isEqualTo(6);
        }
        assertThat(Files.size(out)).isGreaterThan(5000);
        System.out.println("[attachment-samples] " + out.toAbsolutePath());
    }

    @Test
    void mergeWithNoAttachments_returnsMainPdfUnchanged() throws Exception {
        byte[] main = simplePdf("main");
        byte[] merged = merger.merge(main, List.of(), "CR-2026-0002", "ระบบทดสอบ");
        try (PDDocument a = Loader.loadPDF(main); PDDocument b = Loader.loadPDF(merged)) {
            assertThat(b.getNumberOfPages()).isEqualTo(a.getNumberOfPages());
        }
    }

    /* ---------- sample file builders ---------- */

    private byte[] simplePdf(String text) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 18);
                cs.newLineAtOffset(56, page.getMediaBox().getHeight() - 80);
                cs.showText(text);
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private byte[] samplePng() throws Exception {
        BufferedImage img = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x4F, 0x46, 0xE5));
        g.fillRect(0, 0, 600, 400);
        g.setColor(Color.WHITE);
        g.drawString("IMPACT ANALYSIS (sample image)", 40, 200);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private byte[] sampleDocx() throws Exception {
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph p = doc.createParagraph();
            XWPFRun run = p.createRun();
            run.setText("Change Plan (sample .docx) — เอกสารทดสอบ");
            doc.write(out);
            return out.toByteArray();
        }
    }

    private byte[] sampleXlsx() throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            var sheet = wb.createSheet("ผลการดำเนินงาน");
            var row = sheet.createRow(0);
            row.createCell(0).setCellValue("Execution Result (sample .xlsx)");
            wb.write(out);
            return out.toByteArray();
        }
    }
}
