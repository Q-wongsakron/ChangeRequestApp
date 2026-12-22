package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ตรวจสอบ "ความถูกต้องของเนื้อหา" ของไฟล์ที่ render:
 * - PDF มี section/ข้อความสำคัญจริง (สกัดข้อความด้วย PDFTextStripper)
 * - Excel มีชีต/autoFilter/คอลัมน์ระยะเวลา/chart จริง
 * - ข้อมูลว่างต้อง render ได้โดยไม่พัง
 */
class AuditReportOutputVerificationTest {

    private final AuditReportPdfRenderer pdf = new AuditReportPdfRenderer(
            "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
    private final AuditReportExcelRenderer excel = new AuditReportExcelRenderer();

    @Test
    void pdfContainsNewExecutiveSections() throws Exception {
        byte[] bytes = pdf.render(sampleModel());
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text).contains("EXECUTIVE REPORT");
            assertThat(text).contains("บทสรุปผู้บริหาร");
            assertThat(text).contains("สัดส่วนตามสถานะ");
            assertThat(text).contains("สรุปตามความเร่งด่วน");   // cross-tab ใหม่
            assertThat(text).contains("ระยะเวลาเฉลี่ย");        // KPI ใหม่
            assertThat(text).contains("รายละเอียดคำร้องทั้งหมด");
            assertThat(text).contains("ตัวกรองที่ใช้");
            // M1: สารบัญ (เมื่อ > 3 หน้า) + donut legend (watermark ถูกนำออกแล้ว)
            assertThat(text).contains("สารบัญ");
            // M2: bottleneck + SLA
            assertThat(text).contains("คอขวด");
            assertThat(text).contains("SLA");
            // M3: narrative + risk + rollback
            assertThat(text).contains("สรุปผู้บริหารโดยย่อ");
            assertThat(text).contains("Top Risk");
            assertThat(text).contains("Rollback");
            // M4: people page + heatmap + compare
            assertThat(text).contains("ผู้มีส่วนร่วมมากที่สุด");
            assertThat(text).contains("ความถี่การยื่น");
            assertThat(text).contains("ปีก่อนหน้า");   // legend กราฟเปรียบเทียบปี (ปีที่เลือก vs ปีก่อนหน้า)
        }
    }

    @Test
    void excelHasSheetsAutoFilterDurationColumnAndChart() throws Exception {
        byte[] bytes = excel.render(sampleModel());
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(wb.getNumberOfSheets()).isGreaterThanOrEqualTo(2);
            assertThat(wb.getSheetName(0)).isEqualTo("สรุป");
            assertThat(wb.getSheet("รายละเอียดทั้งหมด")).isNotNull();
            // M4: sheet ผู้มีส่วนร่วม (เมื่อมีข้อมูล top requesters/assignees)
            assertThat(wb.getSheet("ผู้มีส่วนร่วม")).isNotNull();

            // autoFilter ที่ชีตแรก
            Sheet sh0 = wb.getSheetAt(0);
            assertThat(wb.getSheet("สรุป")).isNotNull();

            Sheet detail = wb.getSheet("รายละเอียดทั้งหมด");
            Row header = detail.getRow(1); // แถว 0 = banner, แถว 1 = header คอลัมน์
            boolean hasDuration = false;
            boolean hasSla = false;
            for (Cell c : header) {
                if ("ระยะเวลาดำเนินการ (วัน)".equals(c.getStringCellValue())) {
                    hasDuration = true;
                }
                if ("อยู่ใน SLA หรือไม่".equals(c.getStringCellValue())) {
                    hasSla = true;
                }
            }
            assertThat(hasDuration).isTrue();
            assertThat(hasSla).isTrue();
            assertThat(((XSSFSheet) detail).getCTWorksheet().isSetAutoFilter()).isTrue();

            // มี chart ในชีตสรุป
            XSSFSheet s0 = (XSSFSheet) wb.getSheetAt(0);
            assertThat(s0.getDrawingPatriarch()).isNotNull();
            assertThat(s0.getDrawingPatriarch().getCharts()).isNotEmpty();
        }
    }

    @Test
    void pdf_survivesUnsupportedGlyphsAndControlChars() throws Exception {
        AuditReportModel m = sampleModel();
        m.setWatermarkText("CONFIDENTIAL \u009A \u2192 สำหรับผู้บริหาร");
        if (m.getItems() != null && !m.getItems().isEmpty()) {
            m.getItems().get(0).setTitle("หัวข้อ \u009A \u2192 ทดสอบ");
            m.getItems().get(0).setRequesterName("ผู้ยื่น \u009A");
        }
        if (m.getRows() != null && !m.getRows().isEmpty()) {
            m.getRows().get(0).setTitle("แถว \u009A \u2192 ทดสอบ");
            m.getRows().get(0).setChangeReason("เหตุผล \u009A");
            m.getRows().get(0).setRequesterName("ผู้ยื่น \u009A");
            m.getRows().get(0).setAssigneeNames("A \u009A, B");
        }
        assertThat(pdf.render(m).length).isGreaterThan(1000);
        assertThat(excel.render(m).length).isGreaterThan(1000);
    }

    @Test
    void emptyModelRendersWithoutError() throws Exception {        AuditReportModel m = new AuditReportModel();
        m.setGeneratedAt(LocalDateTime.now());
        m.setFilterLabel("ทั้งหมด");
        m.setRangeLabel("");
        m.setSummary(new AuditSummaryDto());
        byte[] p = pdf.render(m);
        byte[] x = excel.render(m);
        assertThat(p.length).isGreaterThan(500);
        assertThat(x.length).isGreaterThan(500);
    }

    /* ---------- sample model ---------- */

    private AuditReportModel sampleModel() {
        AuditReportModel m = new AuditReportModel();
        m.setGeneratedAt(LocalDateTime.now());
        m.setFilterLabel("ระบบ: ระบบทดสอบ | สถานะ: ทั้งหมด | ช่วงเวลา: 1/1/2026 – 31/12/2026");
        m.setRangeLabel("1/1/2026 – 31/12/2026");

        AuditSummaryDto s = new AuditSummaryDto();
        s.setTotal(10);
        s.setDraft(1);
        s.setInProgress(3);
        s.setClosedSuccess(4);
        s.setClosedFailed(1);
        s.setRejected(1);
        s.setCancelled(0);
        m.setSummary(s);
        m.setSuccessRatePct(44);
        m.setUrgent(4);
        m.setNonUrgent(6);
        m.setAvgClosureDays(7.5);

        m.setSlaUrgentDays(3);
        m.setSlaNonUrgentDays(10);
        m.setSlaEvaluated(5);
        m.setSlaOnTime(4);
        m.setSlaOverdue(1);
        m.setBottleneck(new ArrayList<>(List.of(
                new AuditReportModel.BottleneckPhase("ลงนามทบทวน -> อนุมัติ", 3.2),
                new AuditReportModel.BottleneckPhase("วิเคราะห์ -> ลงนามทบทวน", 1.8),
                new AuditReportModel.BottleneckPhase("ดำเนินการ -> ปิดคำร้อง", 0.9))));

        m.setNarrative(new ArrayList<>(List.of(
                "ภาพรวม: คำร้องทั้งหมด 10 รายการ",
                "อัตราความสำเร็จโดยรวม 44%",
                "ปิดภายใน SLA 80% (1 รายการเกิน SLA)")));
        m.setRiskSystems(new ArrayList<>(List.of(
                new AuditReportModel.RiskSystem("ระบบบัญชี", 4, 2, 50),
                new AuditReportModel.RiskSystem("ระบบทดสอบ", 6, 1, 17))));
        m.setRollbackTotal(2);
        m.setRollbackRatePct(20);
        m.setRollbackBySystem(new ArrayList<>(List.of(
                new AuditGroupDto("rb1", "ระบบบัญชี", 2))));
        m.setPrevClosedSuccess(3);
        m.setPrevInProgress(4);
        m.setPrevFailed(2);

        // M4
        m.setTopRequesters(new ArrayList<>(List.of(new AuditGroupDto("r1", "ผู้ยื่น 1", 3))));
        m.setTopAssignees(new ArrayList<>(List.of(new AuditGroupDto("a1", "Assignee A", 4))));
        m.setHeatmap(new ArrayList<>(List.of(
                new AuditReportModel.HeatmapCell(LocalDate.now().minusDays(1), 1),
                new AuditReportModel.HeatmapCell(LocalDate.now(), 3))));
        m.setPrevMonths(new ArrayList<>(List.of(
                new AuditReportModel.MonthBucket("1/2026", 2),
                new AuditReportModel.MonthBucket("2/2026", 5))));

        m.setTopSystems(new ArrayList<>(List.of(
                new AuditGroupDto("s1", "ระบบทดสอบ", 6),
                new AuditGroupDto("s2", "ระบบบัญชี", 4))));
        m.setMonths(new ArrayList<>(List.of(
                new AuditReportModel.MonthBucket("1/2026", 3),
                new AuditReportModel.MonthBucket("2/2026", 7))));

        List<AuditItemDto> items = new ArrayList<>();
        List<AuditExportRow> rows = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ChangeStatus st = i % 2 == 0 ? ChangeStatus.CLOSED_SUCCESS : ChangeStatus.IN_PROGRESS;
            AuditItemDto it = new AuditItemDto();
            it.setChangeId(java.util.UUID.randomUUID());
            it.setChangeCode("CR-2026-" + String.format("%04d", i));
            it.setTitle("รายการทดสอบ " + (i + 1));
            it.setSystemName(i % 2 == 0 ? "ระบบทดสอบ" : "ระบบบัญชี");
            it.setStatus(st);
            it.setCreatedAt(LocalDateTime.now().minusDays(10L * i));
            it.setClosedAt(st == ChangeStatus.CLOSED_SUCCESS ? LocalDateTime.now().minusDays(2) : null);
            items.add(it);

            AuditExportRow r = new AuditExportRow();
            r.setChangeCode(it.getChangeCode());
            r.setTitle(it.getTitle());
            r.setSystemName(it.getSystemName());
            r.setStatus(st);
            r.setUrgency(i % 2 == 0 ? UrgencyLevel.URGENT : UrgencyLevel.NON_URGENT);
            r.setImpactLevel(i % 3 == 0 ? ImpactLevel.HIGH : ImpactLevel.MEDIUM);
            r.setRequesterName("ผู้ยื่น " + (i + 1));
            r.setAssigneeNames("Assignee A");
            r.setCreatedAt(it.getCreatedAt());
            r.setClosedAt(it.getClosedAt());
            rows.add(r);
        }
        m.setItems(items);
        m.setRows(rows);
        m.setTruncatedCount(0);
        return m;
    }
}
