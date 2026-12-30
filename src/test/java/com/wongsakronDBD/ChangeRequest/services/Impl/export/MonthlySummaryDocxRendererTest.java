package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.MonthlySummaryRowDto;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

class MonthlySummaryDocxRendererTest {

    private final MonthlySummaryDocxRenderer renderer = new MonthlySummaryDocxRenderer();

    private MonthlySummaryDto base() {
        MonthlySummaryDto d = new MonthlySummaryDto();
        d.setCeYear(2026);
        d.setBeYear(2569);
        d.setMonth(3);
        d.setMonthNameTh("มีนาคม");
        d.setTitle("ตารางสรุปเหตุการณ์การเปลี่ยนแปลง ประจำเดือน มีนาคม 2569");
        d.setSigner1Name("นายทดสอบ หนึ่ง");
        d.setSigner1Position("ตำแหน่งหนึ่ง");
        d.setSigner2Name("นางทดสอบ สอง");
        d.setSigner2Position("ตำแหน่งสอง");
        return d;
    }

    private MonthlySummaryRowDto row(String recv, String id, String appr, String done, String asg, String detail) {
        MonthlySummaryRowDto r = new MonthlySummaryRowDto();
        r.setReceivedDate(recv);
        r.setChangeId(id);
        r.setApprovedDate(appr);
        r.setCompletedDate(done);
        r.setAssignee(asg);
        r.setDetail(detail);
        return r;
    }

    /** อ่าน word/document.xml ดิบ (เพื่อตรวจข้อความใน text box ด้วย) */
    private String documentXml(byte[] docx) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(docx))) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(e.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        return "";
    }

    @Test
    void rendersTitleRowsSummaryAndSigners() throws Exception {
        MonthlySummaryDto d = base();
        d.getInScope().add(row("05/03/2026", "CHS-6903-001", "06/03/2026", "14/03/2026", "ศรายุทธ", "ปรับปรุงหน้าจอแบบนำส่ง"));
        d.getOutScope().add(row("16/03/2026", "CHN-6903-001", "", "", "ยุทธนา", "อัปเกรด ESXi"));
        d.setInScopeYtd(5);
        d.setOutScopeYtd(2);

        byte[] bytes = renderer.render(d);

        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertThat(doc.getParagraphs().get(0).getText()).contains("มีนาคม 2569");
            List<XWPFTable> t = doc.getTables();
            assertThat(t).hasSize(3);

            // ภายในขอบเขต: 2 แถวหัว + 1 แถวข้อมูล
            assertThat(t.get(0).getNumberOfRows()).isEqualTo(3);
            assertThat(t.get(0).getRow(2).getTableCells().get(0).getText()).isEqualTo("05/03/2026");
            assertThat(t.get(0).getRow(2).getTableCells().get(1).getText()).isEqualTo("CHS-6903-001");
            assertThat(t.get(0).getRow(2).getTableCells().get(5).getText()).isEqualTo("ปรับปรุงหน้าจอแบบนำส่ง");

            // ภายนอกขอบเขต: 1 แถวข้อมูล (ช่องอนุมัติ/เสร็จว่าง)
            assertThat(t.get(1).getNumberOfRows()).isEqualTo(3);
            assertThat(t.get(1).getRow(2).getTableCells().get(1).getText()).isEqualTo("CHN-6903-001");
            assertThat(t.get(1).getRow(2).getTableCells().get(2).getText()).isEmpty();

            // ตารางสรุปสะสมถูกย้ายไปอยู่ในเซลล์ซ้าย (40%) ของ wrapper
            XWPFTable wrapper = t.get(2);
            assertThat(wrapper.getNumberOfRows()).isEqualTo(1);
            XWPFTable summary = wrapper.getRow(0).getCell(0).getTables().get(0);
            assertThat(summary.getRow(1).getTableCells().get(1).getText()).isEqualTo("5");
            assertThat(summary.getRow(2).getTableCells().get(1).getText()).isEqualTo("2");
        }

        // ชื่อผู้ลงนามอยู่ใน text box → ตรวจจาก XML
        String xml = documentXml(bytes);
        assertThat(xml).contains("นายทดสอบ หนึ่ง").contains("ตำแหน่งหนึ่ง").contains("นางทดสอบ สอง").contains("ตำแหน่งสอง");
        assertThat(xml).doesNotContain("นายพงศกร ริยะมงคล");
    }

    @Test
    void signatureMovedToFlow_afterLastTable_noFloatingBox() throws Exception {
        byte[] bytes = renderer.render(base());
        String xml = documentXml(bytes);
        // ไม่มีกล่องลอย/text box อีก (ย้ายไปเป็นเนื้อหาปกติ)
        assertThat(xml).doesNotContain("<w:drawing");
        assertThat(xml).doesNotContain("<w:txbxContent");
        assertThat(xml).doesNotContain("<wp:anchor");
        assertThat(xml).doesNotContain("<mc:AlternateContent");
        // wrapper 2 คอลัมน์ (ซ้าย 40% = ตารางสรุป, ขวา 60% = ลายเซ็น, top-aligned)
        assertThat(xml).contains("<w:tcW w:w=\"2000\" w:type=\"pct\"/>");
        assertThat(xml).contains("<w:tcW w:w=\"3000\" w:type=\"pct\"/>");
        assertThat(xml).contains("<w:vAlign w:val=\"top\"/>");
        // ลายเซ็นถูกวางใน "คอลัมน์ขวา" ของ wrapper
        int rightCell = xml.indexOf("<w:tcW w:w=\"3000\" w:type=\"pct\"/>");
        int signer = xml.indexOf("นายทดสอบ หนึ่ง");
        assertThat(rightCell).isGreaterThanOrEqualTo(0);
        assertThat(signer).isGreaterThan(rightCell);
    }

    @Test
    void emptyScopesShowNoItems() throws Exception {
        MonthlySummaryDto d = base();   // ไม่มีรายการทั้งสองขอบเขต
        byte[] bytes = renderer.render(d);
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            List<XWPFTable> t = doc.getTables();
            assertThat(t.get(0).getNumberOfRows()).isEqualTo(3);
            assertThat(t.get(0).getRow(2).getTableCells().get(0).getText()).isEqualTo("-ไม่มี-");
            assertThat(t.get(1).getNumberOfRows()).isEqualTo(3);
            assertThat(t.get(1).getRow(2).getTableCells().get(0).getText()).isEqualTo("-ไม่มี-");
            XWPFTable wrapper = t.get(2);
            XWPFTable summary = wrapper.getRow(0).getCell(0).getTables().get(0);
            assertThat(summary.getRow(1).getTableCells().get(1).getText()).isEqualTo("0");
        }
    }
}
