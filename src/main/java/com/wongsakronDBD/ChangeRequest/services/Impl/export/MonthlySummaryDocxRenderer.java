package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryRowDto;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * สร้างเอกสาร "ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน" (.docx) จากไฟล์ต้นฉบับเป็นแม่แบบ
 * เพื่อให้รูปแบบ (ฟอนต์/เส้นตาราง/ตำแหน่ง) ตรงกับต้นฉบับ 100%
 */
@Component
public class MonthlySummaryDocxRenderer {

    private static final String TEMPLATE = "templates/monthly-summary-template.docx";

    // ข้อความตั้งต้นในแม่แบบ (แทนที่ด้วยค่าที่ Admin ตั้งไว้)
    private static final String TPL_SIGNER1_NAME = "นายพงศกร ริยะมงคล";
    private static final String TPL_SIGNER1_POS = "นักวิชาการคอมพิวเตอร์ชำนาญการ";
    private static final String TPL_SIGNER2_NAME = "นางศิริพร  ชำนาญชาติ";
    private static final String TPL_SIGNER2_POS = "ผู้อำนวยการศูนย์เทคโนโลยีสารสนเทศและการสื่อสาร";

    private static final Pattern W_T = Pattern.compile("(<w:t[^>]*>)([^<]*)(</w:t>)");

    /** ระยะห่าง (twips) ระหว่างตารางกับบล็อกลายเซ็น — ตั้งได้ผ่าน app.report.signature-gap-twips (1 pt = 20 twips, ค่าเริ่มต้น 240 = 12pt) */
    @org.springframework.beans.factory.annotation.Value("${app.report.signature-gap-twips:240}")
    private int signatureGapTwips = 240;

    /** ช่องว่าง (twips) ระหว่างคอลัมน์ซ้าย (ตารางสรุป) กับขวา (ลายเซ็น) — app.report.column-gap-twips (ดีฟอลต์ 108 ≈ 0.19ซม.) */
    @org.springframework.beans.factory.annotation.Value("${app.report.column-gap-twips:108}")
    private int columnGapTwips = 108;

    public byte[] render(MonthlySummaryDto d) {
        byte[] docx = renderWithPoi(d);
        // ชื่อ/ตำแหน่งผู้ลงนามอยู่ใน "text box" ซึ่ง POI เข้าไม่ถึง → แทนที่ระดับ XML ของ document.xml
        Map<String, String> repl = new LinkedHashMap<>();
        repl.put(TPL_SIGNER1_NAME, d.getSigner1Name());
        repl.put(TPL_SIGNER1_POS, d.getSigner1Position());
        repl.put(TPL_SIGNER2_NAME, d.getSigner2Name());
        repl.put(TPL_SIGNER2_POS, d.getSigner2Position());
        try {
            return replaceInDocumentXml(docx, repl);
        } catch (Exception e) {
            throw new IllegalStateException("แทนที่ข้อมูลผู้ลงนามไม่สำเร็จ: " + e.getMessage(), e);
        }
    }

    // ---------- ส่วนที่ 1: เติมหัวเรื่อง + ตาราง (ผ่าน POI) ----------

    private byte[] renderWithPoi(MonthlySummaryDto d) {
        try (InputStream in = new ClassPathResource(TEMPLATE).getInputStream();
             XWPFDocument doc = new XWPFDocument(in);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            setTitle(doc, d.getTitle());

            List<XWPFTable> tables = doc.getTables();   // 0 = ภายในขอบเขต, 1 = ภายนอกขอบเขต, 2 = สรุปสะสม
            if (tables.size() >= 3) {
                CTRow dataTpl = findRowWithCells(tables.get(0), 6);
                CTRow emptyTpl = findRowWithCells(tables.get(0), 1);
                if (emptyTpl == null) {
                    emptyTpl = findRowWithCells(tables.get(1), 1);
                }
                fillDetailTable(tables.get(0), d.getInScope(), dataTpl, emptyTpl);
                fillDetailTable(tables.get(1), d.getOutScope(), dataTpl, emptyTpl);
                fillSummaryTable(tables.get(2), d.getInScopeYtd(), d.getOutScopeYtd());
            }

            doc.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("สร้างเอกสารรายงานรายเดือนไม่สำเร็จ: " + e.getMessage(), e);
        }
    }

    private void setTitle(XWPFDocument doc, String title) {
        for (XWPFParagraph p : doc.getParagraphs()) {
            String t = p.getText();
            if (t != null && t.contains("ตารางสรุปเหตุการณ์การเปลี่ยนแปลง")) {
                setParagraphText(p, title);
                return;
            }
        }
    }

    /** คัดลอกแถวต้นแบบ (แถวแรกที่มีจำนวนช่องตามที่กำหนด และไม่ใช่แถวหัวตาราง) */
    private CTRow findRowWithCells(XWPFTable table, int cells) {
        for (XWPFTableRow r : table.getRows()) {
            if (r.getTableCells().size() != cells) {
                continue;
            }
            String first = r.getTableCells().get(0).getText();
            if (cells == 6 && first != null && (first.contains("รับเรื่อง") || first.contains("วัน/เดือน/ปี"))) {
                continue;
            }
            return (CTRow) r.getCtRow().copy();
        }
        return null;
    }

    private void fillDetailTable(XWPFTable table, List<MonthlySummaryRowDto> rows, CTRow dataTpl, CTRow emptyTpl) {
        for (int i = table.getNumberOfRows() - 1; i >= 2; i--) {
            table.removeRow(i);
        }
        if (rows == null || rows.isEmpty()) {
            if (emptyTpl != null) {
                XWPFTableRow row = appendRow(table, emptyTpl);
                setCellText(row.getTableCells().get(0), "-ไม่มี-");
            }
            return;
        }
        if (dataTpl == null) {
            return;
        }
        for (MonthlySummaryRowDto x : rows) {
            XWPFTableRow row = appendRow(table, dataTpl);
            List<XWPFTableCell> c = row.getTableCells();
            if (c.size() >= 6) {
                setCellText(c.get(0), x.getReceivedDate());
                setCellText(c.get(1), x.getChangeId());
                setCellText(c.get(2), x.getApprovedDate());
                setCellText(c.get(3), x.getCompletedDate());
                setCellText(c.get(4), x.getAssignee());
                setCellText(c.get(5), x.getDetail());
            }
        }
    }

    private XWPFTableRow appendRow(XWPFTable table, CTRow template) {
        CTRow tr = table.getCTTbl().addNewTr();
        tr.set(template);
        return new XWPFTableRow(tr, table);
    }

    private void fillSummaryTable(XWPFTable table, int inYtd, int outYtd) {
        if (table.getNumberOfRows() >= 3) {
            setCellText(table.getRow(1).getTableCells().get(1), String.valueOf(inYtd));
            setCellText(table.getRow(2).getTableCells().get(1), String.valueOf(outYtd));
        }
    }

    private void setParagraphText(XWPFParagraph p, String text) {
        List<XWPFRun> runs = p.getRuns();
        CTRPr keepRPr = null;
        if (!runs.isEmpty() && runs.get(0).getCTR().isSetRPr()) {
            keepRPr = (CTRPr) runs.get(0).getCTR().getRPr().copy();
        }
        for (int i = runs.size() - 1; i >= 0; i--) {
            p.removeRun(i);
        }
        XWPFRun run = p.createRun();
        if (keepRPr != null) {
            run.getCTR().setRPr(keepRPr);
        }
        run.setText(text == null ? "" : text);
    }

    private void setCellText(XWPFTableCell cell, String text) {
        List<XWPFParagraph> ps = cell.getParagraphs();
        CTPPr keepPPr = null;
        CTRPr keepRPr = null;
        if (!ps.isEmpty()) {
            XWPFParagraph first = ps.get(0);
            if (first.getCTP().isSetPPr()) {
                keepPPr = (CTPPr) first.getCTP().getPPr().copy();
            }
            if (!first.getRuns().isEmpty() && first.getRuns().get(0).getCTR().isSetRPr()) {
                keepRPr = (CTRPr) first.getRuns().get(0).getCTR().getRPr().copy();
            }
        }
        for (int i = cell.getParagraphs().size() - 1; i >= 0; i--) {
            cell.removeParagraph(i);
        }
        XWPFParagraph p = cell.addParagraph();
        if (keepPPr != null) {
            p.getCTP().setPPr(keepPPr);
        }
        XWPFRun run = p.createRun();
        if (keepRPr != null) {
            run.getCTR().setRPr(keepRPr);
        }
        run.setText(text == null ? "" : text);
    }

    // ---------- ส่วนที่ 2: แทนที่ข้อความระดับ XML (ครอบคลุม text box) ----------

    private byte[] replaceInDocumentXml(byte[] docx, Map<String, String> replacements) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(docx));
             ZipOutputStream zout = new ZipOutputStream(out)) {
            byte[] buf = new byte[8192];
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null) {
                zout.putNextEntry(new ZipEntry(e.getName()));
                if ("word/document.xml".equals(e.getName())) {
                    String xml = new String(zin.readAllBytes(), StandardCharsets.UTF_8);
                    for (Map.Entry<String, String> en : replacements.entrySet()) {
                        xml = replaceAcrossRuns(xml, en.getKey(), en.getValue());
                    }
                    // จัดเลย์เอาต์ส่วนท้าย: ย้าย "ตารางสรุปสะสม" (ซ้าย 40%) + "กล่องลายเซ็น" (ขวา 60%) มาวางคู่กันใต้ตาราง "ภายนอกขอบเขต"
                    xml = relayoutFooter(xml);
                    zout.write(xml.getBytes(StandardCharsets.UTF_8));
                } else {
                    int n;
                    while ((n = zin.read(buf)) > 0) {
                        zout.write(buf, 0, n);
                    }
                }
                zout.closeEntry();
            }
        }
        return out.toByteArray();
    }

    /**
     * แทนที่ข้อความที่อาจถูกตัดขวางหลาย <w:t>/run: วางข้อความใหม่ใน <w:t> แรกที่ทับซ้อน
     * และล้าง <w:t> ที่เหลือ (คงรูปแบบของ run แรกไว้)
     */
    private String replaceAcrossRuns(String xml, String from, String to) {
        if (from == null || from.isEmpty() || to == null || to.isEmpty() || from.equals(to)) {
            return xml;
        }
        while (true) {
            Matcher m = W_T.matcher(xml);
            StringBuilder full = new StringBuilder();
            List<int[]> spans = new ArrayList<>();   // [textStart, textEnd, xmlContentStart, xmlContentEnd]
            while (m.find()) {
                int ts = full.length();
                full.append(m.group(2));
                spans.add(new int[]{ts, full.length(), m.start(2), m.end(2)});
            }
            int idx = full.indexOf(from);
            if (idx < 0) {
                return xml;
            }
            int end = idx + from.length();
            int[] first = null;
            int[] last = null;
            for (int[] sp : spans) {
                if (sp[1] <= idx || sp[0] >= end) {
                    continue;
                }
                if (first == null) {
                    first = sp;
                }
                last = sp;
            }
            if (first == null) {
                return xml;
            }
            // คงข้อความที่อยู่ก่อน/หลังช่วงที่แทนที่ ภายใน run แรก/สุดท้าย (เช่นวงเล็บรอบชื่อ)
            String prefix = full.substring(first[0], idx);
            String suffix = full.substring(end, last[1]);
            xml = xml.substring(0, first[2]) + prefix + escapeXml(to) + suffix + xml.substring(last[3]);
        }
    }

    private String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * จัดเลย์เอาต์ส่วนท้ายใหม่: ใต้ตารางที่ 2 ("ภายนอกขอบเขต") ให้วาง 2 คอลัมน์คู่กัน (เริ่ม Y เดียวกัน):
     *   ซ้าย 40% = ตารางสรุปสะสม (ตารางที่ 3) · ขวา 60% = บล็อกลายเซ็น (จากกล่องลอยเดิม)
     * ใช้ "ตาราง wrapper 1 แถว 2 เซลล์" (ไม่มีเส้นขอบ, cells top-aligned, ความกว้าง pct 40/60)
     * → โปรแกรมจัดหน้า (Word/LibreOffice) คำนวณ Y เองจากความสูงจริงของตารางด้านบน + ระยะที่กำหนด (ไม่ hardcode พิกัด)
     */
    private String relayoutFooter(String xml) {
        // 1) ดึงเนื้อหาลายเซ็นจากกล่องลอย (mc:AlternateContent) แล้วลบกล่องลอยออกทั้งบล็อก
        String sign = null;
        int ac = xml.indexOf("<mc:AlternateContent");
        while (ac >= 0) {
            int acEnd = xml.indexOf("</mc:AlternateContent>", ac);
            if (acEnd < 0) { break; }
            int acEndEx = acEnd + "</mc:AlternateContent>".length();
            String alt = xml.substring(ac, acEndEx);
            if (alt.contains("<w:txbxContent>")) {
                int tc = alt.indexOf("<w:txbxContent>");
                int tcE = alt.indexOf("</w:txbxContent>");
                if (tc >= 0 && tcE >= 0) {
                    sign = alt.substring(tc + "<w:txbxContent>".length(), tcE);
                }
                xml = xml.substring(0, ac) + xml.substring(acEndEx);
                break;
            }
            ac = xml.indexOf("<mc:AlternateContent", acEndEx);
        }
        if (sign == null) { return xml; }

        // 2) ตำแหน่งตาราง: 1=ภายในขอบเขต, 2=ภายนอกขอบเขต, 3=สรุปสะสม
        int t1End = nth(xml, "</w:tbl>", 2);
        int t2Start = nth(xml, "<w:tbl>", 3);
        int t2End = nth(xml, "</w:tbl>", 3);
        if (t1End < 0 || t2Start < 0 || t2End < 0) { return xml; }
        t1End += "</w:tbl>".length();
        t2End += "</w:tbl>".length();
        String table2 = xml.substring(t2Start, t2End);
        // ให้ตารางสรุปยืดเต็มความกว้างเซลล์ (100% ของเซลล์ = 40% ของ content) → ไม่ล้น
        table2 = table2.replaceFirst("<w:tblW[^>]*/>", "<w:tblW w:w=\"5000\" w:type=\"pct\"/>");
        // 3) ลบตารางสรุปเดิมออกจากตำแหน่งเดิม
        xml = xml.substring(0, t2Start) + xml.substring(t2End);

        // 4) สร้าง wrapper 2 คอลัมน์ (40% / 60%) + ช่องว่างระหว่างคอลัมน์ (cellMar right)
        String gap = String.valueOf(Math.max(0, columnGapTwips));
        String wrapper =
                "<w:tbl><w:tblPr><w:tblW w:w=\"5000\" w:type=\"pct\"/><w:tblLayout w:type=\"fixed\"/>"
                + "<w:tblBorders>"
                + "<w:top w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "<w:left w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "<w:bottom w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "<w:right w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "<w:insideH w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "<w:insideV w:val=\"none\" w:sz=\"0\" w:space=\"0\" w:color=\"auto\"/>"
                + "</w:tblBorders>"
                + "<w:tblCellMar><w:top w:w=\"0\" w:type=\"dxa\"/><w:left w:w=\"0\" w:type=\"dxa\"/>"
                + "<w:bottom w:w=\"0\" w:type=\"dxa\"/><w:right w:w=\"" + gap + "\" w:type=\"dxa\"/></w:tblCellMar>"
                + "</w:tblPr>"
                + "<w:tblGrid><w:gridCol w:w=\"3744\"/><w:gridCol w:w=\"5616\"/></w:tblGrid>"
                + "<w:tr>"
                + "<w:tc><w:tcPr><w:tcW w:w=\"2000\" w:type=\"pct\"/><w:vAlign w:val=\"top\"/></w:tcPr>" + table2 + "<w:p/></w:tc>"
                + "<w:tc><w:tcPr><w:tcW w:w=\"3000\" w:type=\"pct\"/><w:vAlign w:val=\"top\"/></w:tcPr>" + sign + "</w:tc>"
                + "</w:tr></w:tbl>";

        // 5) ระยะห่างจากตารางด้านบน + แทรก wrapper หลังตาราง "ภายนอกขอบเขต"
        //    (ต้องมีย่อหน้าคั่น มิฉะนั้น Word จะรวมตารางสองตัวติดกันเข้าด้วยกัน)
        String spacer = "<w:p><w:pPr><w:spacing w:before=\"" + Math.max(0, signatureGapTwips) + "\" w:after=\"0\"/></w:pPr></w:p>";
        return xml.substring(0, t1End) + spacer + wrapper + xml.substring(t1End);
    }

    private static int nth(String s, String needle, int n) {
        int idx = -1;
        for (int k = 0; k < n; k++) {
            idx = s.indexOf(needle, idx + 1);
            if (idx < 0) { return -1; }
        }
        return idx;
    }
}
