package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeType;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ImpactLevel;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * สร้างไฟล์ตัวอย่าง (mock data) สำหรับตรวจหน้าตา PDF/Excel ก่อนต่อข้อมูลจริง
 * ผลลัพธ์อยู่ที่ target/export-samples/
 */
class AuditReportSampleGeneratorTest {

    @Test
    void generateSampleFiles() throws Exception {
        AuditReportPdfRenderer pdf = new AuditReportPdfRenderer(
                "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
        AuditReportExcelRenderer excel = new AuditReportExcelRenderer();

        AuditReportModel m = sampleModel();

        Path dir = Paths.get("target", "export-samples");
        Files.createDirectories(dir);
        Path pdfFile = dir.resolve("CR-Report_SAMPLE.pdf");
        Path xlsxFile = dir.resolve("CR-Report_SAMPLE.xlsx");
        Files.write(pdfFile, pdf.render(m));
        Files.write(xlsxFile, excel.render(m));

        assertThat(Files.size(pdfFile)).isGreaterThan(1000);
        assertThat(Files.size(xlsxFile)).isGreaterThan(1000);
        System.out.println("[export-samples] " + pdfFile.toAbsolutePath());
        System.out.println("[export-samples] " + xlsxFile.toAbsolutePath());
    }

    @Test
    void generateEmptyReport_doesNotFail() throws Exception {
        AuditReportPdfRenderer pdf = new AuditReportPdfRenderer(
                "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
        AuditReportExcelRenderer excel = new AuditReportExcelRenderer();

        AuditReportModel m = new AuditReportModel();
        m.setGeneratedAt(LocalDateTime.now());
        m.setFilterLabel("ทั้งหมด");
        m.setRangeLabel("");
        m.setSummary(new AuditSummaryDto()); // ทุกค่า 0
        // ไม่มี items/rows/topSystems/months

        Path dir = Paths.get("target", "export-samples");
        Files.createDirectories(dir);
        byte[] p = pdf.render(m);
        byte[] x = excel.render(m);
        Files.write(dir.resolve("CR-Report_EMPTY.pdf"), p);
        Files.write(dir.resolve("CR-Report_EMPTY.xlsx"), x);
        assertThat(p.length).isGreaterThan(1000);
        assertThat(x.length).isGreaterThan(1000);
    }

    @Test
    void generateLargeReport_quarterAggregationAndTruncation() throws Exception {
        AuditReportPdfRenderer pdf = new AuditReportPdfRenderer(
                "classpath:fonts/THSarabunNew.ttf", "classpath:fonts/THSarabunNew-Bold.ttf");
        AuditReportExcelRenderer excel = new AuditReportExcelRenderer();

        AuditReportModel m = sampleModel();
        // 15 เดือน → เข้าเส้นทางสรุปเป็นไตรมาส
        List<AuditReportModel.MonthBucket> months = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            months.add(new AuditReportModel.MonthBucket((i % 12 + 1) + "/" + (2025 + i / 12), 3 + i));
        }
        m.setMonths(months);
        // >300 แถว → PDF ตัดตาราง
        List<AuditItemDto> many = new ArrayList<>();
        for (int i = 0; i < 320; i++) {
            AuditItemDto it = new AuditItemDto();
            it.setChangeId(java.util.UUID.randomUUID());
            it.setChangeCode("CR-2026-" + String.format("%04d", i));
            it.setTitle("รายการที่ " + (i + 1));
            it.setSystemName("ระบบ " + (i % 7));
            it.setStatus(ChangeStatus.IN_PROGRESS);
            it.setCreatedAt(LocalDateTime.now().minusDays(i));
            many.add(it);
        }
        m.setItems(new ArrayList<>(many.subList(0, 300)));
        m.setTruncatedCount(20);

        Path dir = Paths.get("target", "export-samples");
        Files.createDirectories(dir);
        Files.write(dir.resolve("CR-Report_LARGE.pdf"), pdf.render(m));
        Files.write(dir.resolve("CR-Report_LARGE.xlsx"), excel.render(m));
        assertThat(Files.size(dir.resolve("CR-Report_LARGE.pdf"))).isGreaterThan(1000);
    }

    private AuditReportModel sampleModel() {
        AuditReportModel m = new AuditReportModel();
        m.setGeneratedAt(LocalDateTime.now());
        m.setFilterLabel("ระบบ: ทั้งหมด | สถานะ: ทั้งหมด | ความเร่งด่วน: ทั้งหมด | ระดับผลกระทบ: ทั้งหมด | ช่วงเวลา: 1/1/2026 – 31/12/2026");
        m.setRangeLabel("1/1/2026 – 31/12/2026");

        AuditSummaryDto s = new AuditSummaryDto();
        s.setTotal(87);
        s.setDraft(6);
        s.setInProgress(28);
        s.setClosedSuccess(41);
        s.setClosedFailed(6);
        s.setRejected(4);
        s.setCancelled(2);
        s.setPrevTotal(72);
        s.setPrevFrom(LocalDate.of(2025, 1, 1));
        s.setPrevTo(LocalDate.of(2025, 12, 31));
        m.setSummary(s);
        m.setSuccessRatePct(Math.round(41 * 100f / (87 - 6)));
        m.setUrgent(33);
        m.setNonUrgent(54);
        m.setAvgClosureDays(6.4);
        m.setSlaUrgentDays(3);
        m.setSlaNonUrgentDays(10);
        m.setSlaEvaluated(47);
        m.setSlaOnTime(38);
        m.setSlaOverdue(9);
        m.setBottleneck(new ArrayList<>(List.of(
                new AuditReportModel.BottleneckPhase("ลงนามทบทวน -> อนุมัติ", 3.2),
                new AuditReportModel.BottleneckPhase("วิเคราะห์ -> ลงนามทบทวน", 2.1),
                new AuditReportModel.BottleneckPhase("ส่งคำขอ -> จัดประเภท", 1.4),
                new AuditReportModel.BottleneckPhase("ดำเนินการ -> ปิดคำร้อง", 0.8))));
        m.setNarrative(new ArrayList<>(List.of(
                "ภาพรวม: คำร้องทั้งหมด 87 รายการ (+21% เทียบช่วงก่อนหน้า)",
                "อัตราความสำเร็จโดยรวม 84%",
                "ปิดภายใน SLA 81% (9 รายการเกิน SLA)",
                "ขั้นตอนที่ใช้เวลานานที่สุด: ลงนามทบทวน -> อนุมัติ เฉลี่ย 3.2 วัน")));
        m.setRiskSystems(new ArrayList<>(List.of(
                new AuditReportModel.RiskSystem("ระบบบัญชีเจ้าหนี้", 8, 3, 38),
                new AuditReportModel.RiskSystem("ระบบยื่นแบบออนไลน์", 18, 4, 22),
                new AuditReportModel.RiskSystem("ระบบจัดเก็บเอกสาร", 12, 2, 17))));
        m.setRollbackTotal(3);
        m.setRollbackRatePct(3);
        m.setRollbackBySystem(new ArrayList<>(List.of(
                new AuditGroupDto("rb1", "ระบบบัญชีเจ้าหนี้", 2),
                new AuditGroupDto("rb2", "ระบบยื่นแบบออนไลน์", 1))));
        m.setPrevClosedSuccess(38);
        m.setPrevInProgress(24);
        m.setPrevFailed(10);
        // M4
        m.setTopRequesters(new ArrayList<>(List.of(
                new AuditGroupDto("r1", "สมชาย ใจดี", 9),
                new AuditGroupDto("r2", "ปิยะ มั่นคง", 7),
                new AuditGroupDto("r3", "กมล สุขศรี", 5))));
        m.setTopAssignees(new ArrayList<>(List.of(
                new AuditGroupDto("a1", "สมปอง ผู้ดำเนินการ", 12),
                new AuditGroupDto("a2", "วิชัย ช่างระบบ", 8))));
        m.setHeatmap(new ArrayList<>(List.of(
                new AuditReportModel.HeatmapCell(LocalDate.now().minusDays(6), 1),
                new AuditReportModel.HeatmapCell(LocalDate.now().minusDays(4), 3),
                new AuditReportModel.HeatmapCell(LocalDate.now().minusDays(2), 2),
                new AuditReportModel.HeatmapCell(LocalDate.now(), 4))));
        m.setPrevMonths(new ArrayList<>(List.of(
                new AuditReportModel.MonthBucket("11/2025", 4),
                new AuditReportModel.MonthBucket("12/2025", 6))));

        m.setTopSystems(new ArrayList<>(List.of(
                new AuditGroupDto("sys-1", "ระบบทะเบียนผู้เสียภาษี", 24),
                new AuditGroupDto("sys-2", "ระบบยื่นแบบออนไลน์", 18),
                new AuditGroupDto("sys-3", "ระบบจัดเก็บเอกสาร", 12),
                new AuditGroupDto("sys-4", "ระบบบัญชีเจ้าหนี้", 8),
                new AuditGroupDto("sys-5", "ระบบแจ้งเตือน LINE", 5))));

        m.setMonths(new ArrayList<>(List.of(
                new AuditReportModel.MonthBucket("1/2026", 5),
                new AuditReportModel.MonthBucket("2/2026", 8),
                new AuditReportModel.MonthBucket("3/2026", 12),
                new AuditReportModel.MonthBucket("4/2026", 9),
                new AuditReportModel.MonthBucket("5/2026", 15))));

        List<AuditItemDto> items = new ArrayList<>();
        List<AuditExportRow> rows = new ArrayList<>();
        ChangeStatus[] statuses = {ChangeStatus.CLOSED_SUCCESS, ChangeStatus.MONITORING, ChangeStatus.PENDING_APPROVAL,
                ChangeStatus.IN_PROGRESS, ChangeStatus.CLOSED_FAILED, ChangeStatus.REJECTED};
        String[] systems = {"ระบบทะเบียนผู้เสียภาษี", "ระบบยื่นแบบออนไลน์", "ระบบจัดเก็บเอกสาร"};
        for (int i = 0; i < 12; i++) {
            ChangeStatus st = statuses[i % statuses.length];
            String sys = systems[i % systems.length];
            AuditItemDto it = new AuditItemDto();
            it.setChangeId(java.util.UUID.randomUUID());
            it.setChangeCode("CR-2026-" + String.format("%04d", 100 + i));
            it.setTitle("ปรับปรุงฟังก์ชันรายงานและแก้ไขข้อผิดพลาดของระบบ (ตัวอย่างที่ " + (i + 1) + ")");
            it.setSystemName(sys);
            it.setStatus(st);
            it.setUrgency(i % 2 == 0 ? UrgencyLevel.URGENT : UrgencyLevel.NON_URGENT);
            it.setImpactLevel(i % 3 == 0 ? ImpactLevel.HIGH : ImpactLevel.MEDIUM);
            it.setRequesterName("ผู้ยื่นคำขอ " + (i + 1));
            it.setAssigneeNames(List.of("ผู้รับผิดชอบ A", "ผู้รับผิดชอบ B"));
            it.setCreatedAt(LocalDateTime.now().minusDays(i * 7));
            it.setClosedAt(st == ChangeStatus.CLOSED_SUCCESS || st == ChangeStatus.CLOSED_FAILED ? LocalDateTime.now().minusDays(i) : null);
            items.add(it);

            AuditExportRow r = new AuditExportRow();
            r.setChangeCode(it.getChangeCode());
            r.setIncidentId("INC-" + (2000 + i));
            r.setTitle(it.getTitle());
            r.setChangeReason("เหตุผลความจำเป็นในการเปลี่ยนแปลง (ตัวอย่าง)");
            r.setSystemName(sys);
            r.setStatus(st);
            r.setChangeType(i % 2 == 0 ? ChangeType.STANDARD : ChangeType.MINOR);
            r.setUrgency(it.getUrgency());
            r.setImpactLevel(it.getImpactLevel());
            r.setRequesterName(it.getRequesterName());
            r.setAssigneeNames("ผู้รับผิดชอบ A, ผู้รับผิดชอบ B");
            r.setCreatedAt(it.getCreatedAt());
            r.setSubmittedAt(it.getCreatedAt().plusHours(3));
            r.setExpectedCompletionDate(LocalDate.now().plusDays(10));
            r.setClosedAt(it.getClosedAt());
            r.setAnalyzedByName("System Owner");
            r.setAnalyzedAt(it.getCreatedAt().plusDays(1));
            r.setReviewedByName("Change Manager");
            r.setReviewedAt(it.getCreatedAt().plusDays(2));
            r.setReviewNote("ทบทวนแล้ว เห็นชอบให้ดำเนินการ");
            r.setApprovalSummary("Service Owner (APPROVED · " + LocalDate.now().minusDays(3) + ")");
            r.setExecutedByName("Assignee");
            r.setExecutedAt(it.getCreatedAt().plusDays(4));
            r.setAcknowledgedByName(it.getClosedAt() != null ? "Service Owner" : null);
            r.setAcknowledgedAt(it.getClosedAt() != null ? it.getClosedAt().plusDays(1) : null);
            rows.add(r);
        }
        m.setItems(items);
        m.setRows(rows);
        m.setTruncatedCount(0);
        return m;
    }
}
