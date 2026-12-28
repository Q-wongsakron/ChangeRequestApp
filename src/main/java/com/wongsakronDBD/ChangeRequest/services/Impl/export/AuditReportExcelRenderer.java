package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.AxisCrosses;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.BarDirection;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.XDDFBarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFCategoryAxis;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFNumericalDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFValueAxis;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * สร้างไฟล์ Excel (.xlsx) ของรายงานย้อนหลัง (Apache POI)
 *
 * ชีตที่ได้
 *  1) สรุป                 — ตัวชี้วัด + ระบบที่เปลี่ยนแปลงมากสุด + สัดส่วนตามประเภท + กราฟ
 *  2) แยกตามประเภท         — เปรียบเทียบ Major / Minor / Standard / Emergency + กราฟ + ประเภท × ระดับผลกระทบ
 *  3) รายละเอียดทั้งหมด     — ทุกรายการ (autoFilter, freeze header + คอลัมน์แรก)
 *  4) Major / Minor / Standard / Emergency — รายละเอียดแยกตามประเภท (สร้างเฉพาะประเภทที่มีข้อมูล)
 *  5) ผู้มีส่วนร่วม         — (ถ้าเปิดใช้)
 *
 * ตกแต่ง: แบนเนอร์หัวชีต, สีประจำประเภท, tab color, zebra, wrap ข้อความยาว, ตั้งค่าพิมพ์แนวนอน fit-to-width
 */
@Component
public class AuditReportExcelRenderer {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("d/M/yyyy HH:mm");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("d/M/yyyy");

    private static final int BRAND = 0x4F46E5;
    private static final int INK = 0x1E293B;
    private static final int MUTED = 0x64748B;
    private static final int LIGHT = 0xF1F5F9;
    private static final int BAND = 0xF7F8FE;
    private static final int BORDER = 0xE2E8F0;

    private static final String[] DETAIL_HEADERS = {
            "เลขที่คำขอ", "Incident ID", "หัวข้อ", "เหตุผล", "ระบบ", "Scope", "ประเภท", "หมวด (HW/App)", "สถานะ", "ความเร่งด่วน", "ระดับผลกระทบ",
            "ผู้ยื่นคำขอ", "ผู้รับผิดชอบ", "วันที่สร้าง", "วันที่ส่ง", "วันที่คาดว่าจะเสร็จ", "วันที่ปิด", "ระยะเวลาดำเนินการ (วัน)",
            "ผู้วิเคราะห์", "วันที่วิเคราะห์", "ผู้ลงนามทบทวน", "วันที่ลงนามทบทวน", "บันทึกทบทวน",
            "การอนุมัติ", "ผู้ดำเนินการ", "วันที่ดำเนินการ", "ผู้ลงนามรับทราบ", "วันที่รับทราบ", "อยู่ใน SLA หรือไม่"
    };
    /** คอลัมน์ที่ข้อความยาว → wrap */
    private static final int COL_TITLE = 2;
    private static final int COL_REASON = 3;
    private static final int COL_REVIEW_NOTE = 21;
    private static final int COL_TYPE = 5;
    private static final int COL_STATUS = 7;

    private static final int SYSTEMS_COL_LABEL = 3; // D
    private static final int SYSTEMS_COL_VALUE = 4; // E

    /* ============================== ENTRY ============================== */

    public byte[] render(AuditReportModel m) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles st = new Styles(wb);
            List<AuditExportRow> rows = m.getRows() == null ? List.of() : m.getRows();
            List<AuditTypeStats.TypeStat> types = AuditTypeStats.compute(rows);

            summarySheet(wb, m, st, types);
            typeSheet(wb, m, st, types, rows);
            detailSheet(wb, "รายละเอียดทั้งหมด", "รายละเอียดคำร้องทั้งหมด", rows, m, st, BRAND);
            for (AuditTypeStats.TypeStat t : types) {
                List<AuditExportRow> sub = new ArrayList<>();
                for (AuditExportRow r : rows) {
                    if (AuditTypeStats.keyOf(r).equals(t.key())) {
                        sub.add(r);
                    }
                }
                if (!sub.isEmpty()) {
                    detailSheet(wb, t.label(), "รายละเอียดคำร้องประเภท " + t.label() + " — " + t.description(),
                            sub, m, st, t.rgb());
                }
            }
            boolean hasReq = m.isIncludeRequesters() && m.getTopRequesters() != null && !m.getTopRequesters().isEmpty();
            boolean hasAsg = m.isIncludeAssignees() && m.getTopAssignees() != null && !m.getTopAssignees().isEmpty();
            if (hasReq || hasAsg) {
                peopleSheet(wb, m, st);
            }

            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ Excel รายงานไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    /* ============================== SHEET: สรุป ============================== */

    private void summarySheet(Workbook wb, AuditReportModel m, Styles st, List<AuditTypeStats.TypeStat> types) {
        Sheet sh = wb.createSheet("สรุป");
        prepare(sh, BRAND, true);

        banner(sh, 0, 5, "รายงานสรุปการเปลี่ยนแปลงระบบ (Change Request)", st.title);
        setStr(sh, 1, 0, "จัดทำโดยระบบ Digital Change Request — ใช้ประกอบการประชุม/ตัดสินใจ", st.subtitle);

        setStr(sh, 2, 0, "ช่วงเวลาที่ครอบคลุม", st.bold);
        setStr(sh, 2, 1, safe(m.getRangeLabel()), null);
        setStr(sh, 3, 0, "ตัวกรองที่ใช้", st.bold);
        setStr(sh, 3, 1, safe(m.getFilterLabel()), null);
        setStr(sh, 4, 0, "วันที่ออกรายงาน", st.bold);
        setStr(sh, 4, 1, m.getGeneratedAt() == null ? "-" : m.getGeneratedAt().format(DT), null);

        int start = 6;

        // ---- left block: ตัวชี้วัด / ค่า ----
        setStr(sh, start, 0, "ตัวชี้วัด", st.header);
        setStr(sh, start, 1, "ค่า", st.header);
        long total = m.getSummary() == null ? 0 : m.getSummary().getTotal();
        long cs = m.getSummary() == null ? 0 : m.getSummary().getClosedSuccess();
        long ip = m.getSummary() == null ? 0 : m.getSummary().getInProgress();
        long failed = m.getSummary() == null ? 0
                : (m.getSummary().getClosedFailed() + m.getSummary().getRejected() + m.getSummary().getCancelled());
        long draft = m.getSummary() == null ? 0 : m.getSummary().getDraft();

        int r = start + 1;
        r = metric(sh, r, "จำนวน CR ทั้งหมด", total, st);
        r = metric(sh, r, "ปิดสำเร็จ", cs, st);
        r = metric(sh, r, "กำลังดำเนินการ", ip, st);
        r = metric(sh, r, "ยุติ/ไม่อนุมัติ/ยกเลิก", failed, st);
        r = metric(sh, r, "ร่าง", draft, st);
        r = metric(sh, r, "อัตราความสำเร็จ (%)", m.getSuccessRatePct(), st);
        r = metric(sh, r, "ระยะเวลาเฉลี่ยในการปิด CR (วัน)", Math.round(m.getAvgClosureDays() * 10) / 10.0, st);
        if (m.getSlaEvaluated() > 0) {
            int slaPct = (int) Math.round(m.getSlaOnTime() * 100.0 / m.getSlaEvaluated());
            r = metric(sh, r, "ปิดภายใน SLA (%) — เร่งด่วน ≤ " + m.getSlaUrgentDays()
                    + " วัน / ไม่เร่งด่วน ≤ " + m.getSlaNonUrgentDays() + " วัน", slaPct, st);
            r = metric(sh, r, "เกิน SLA (รายการ)", m.getSlaOverdue(), st);
        }
        r = metric(sh, r, "เร่งด่วน", m.getUrgent(), st);
        r = metric(sh, r, "ไม่เร่งด่วน", m.getNonUrgent(), st);
        if (m.getSummary() != null && m.getSummary().getPrevFrom() != null) {
            r = metric(sh, r, "จำนวนช่วงก่อนหน้า", m.getSummary().getPrevTotal(), st);
            r = metric(sh, r, "ช่วงก่อนหน้า",
                    m.getSummary().getPrevFrom().format(D) + " – " + m.getSummary().getPrevTo().format(D), st);
        }

        // ---- สัดส่วนตามประเภท (ใต้ตัวชี้วัด) ----
        r += 1;
        setStr(sh, r, 0, "ประเภทการเปลี่ยนแปลง", st.header);
        setStr(sh, r, 1, "จำนวน CR", st.header);
        r++;
        for (AuditTypeStats.TypeStat t : types) {
            setStr(sh, r, 0, t.label() + "  (" + t.sharePct() + "%)", st.type(t.key()));
            setNum(sh, r, 1, t.total(), st.boxNum);
            r++;
        }

        // ---- right block: ระบบ / จำนวน CR ----
        setStr(sh, start, SYSTEMS_COL_LABEL, "ระบบ", st.header);
        setStr(sh, start, SYSTEMS_COL_VALUE, "จำนวน CR", st.header);
        int rs = start + 1;
        List<com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto> tops =
                m.getTopSystems() == null ? List.of() : m.getTopSystems();
        for (var g : tops) {
            setStr(sh, rs, SYSTEMS_COL_LABEL, safe(g.getLabel()), st.boxText);
            setNum(sh, rs, SYSTEMS_COL_VALUE, g.getCount(), st.boxNum);
            rs++;
        }
        int sysFirst = start + 1;
        int sysLast = rs - 1;
        if (sysLast >= sysFirst && sh instanceof XSSFSheet) {
            barChart((XSSFSheet) sh, "จำนวน CR แยกตามระบบ", "จำนวน CR",
                    SYSTEMS_COL_LABEL, SYSTEMS_COL_VALUE, sysFirst, sysLast, 6, 4, 15, 22, false);
        }

        sh.createFreezePane(0, 1);
        autoWidth(sh, SYSTEMS_COL_VALUE + 1, 5);
    }

    private int metric(Sheet sh, int r, String label, Object value, Styles st) {
        setStr(sh, r, 0, label, st.boxText);
        Row row = sh.getRow(r);
        Cell vc = row.createCell(1);
        if (value instanceof Double dv) {
            vc.setCellValue(dv);
            vc.setCellStyle(st.boxDec);
        } else if (value instanceof Number nv) {
            vc.setCellValue(nv.doubleValue());
            vc.setCellStyle(st.boxNum);
        } else {
            vc.setCellValue(String.valueOf(value));
            vc.setCellStyle(st.boxText);
        }
        return r + 1;
    }

    /* ============================== SHEET: แยกตามประเภท ============================== */

    private void typeSheet(Workbook wb, AuditReportModel m, Styles st,
                           List<AuditTypeStats.TypeStat> types, List<AuditExportRow> rows) {
        Sheet sh = wb.createSheet("แยกตามประเภท");
        prepare(sh, 0xE11D48, true);

        banner(sh, 0, 10, "สรุปตามประเภทการเปลี่ยนแปลง (Major / Minor / Standard / Emergency)", st.title);
        setStr(sh, 1, 0, "ช่วงเวลา: " + safe(m.getRangeLabel()) + "   ·   ตัวกรอง: " + safe(m.getFilterLabel()), st.subtitle);

        String[] heads = {"ประเภท", "คำอธิบาย", "จำนวน CR", "สัดส่วน (%)", "ปิดสำเร็จ", "กำลังดำเนินการ",
                "ยุติ/ไม่อนุมัติ/ยกเลิก", "ร่าง", "เร่งด่วน", "อัตราปิดสำเร็จ (%)", "เฉลี่ยปิด (วัน)"};
        int hr = 3;
        for (int i = 0; i < heads.length; i++) {
            setStr(sh, hr, i, heads[i], st.header);
        }
        sh.getRow(hr).setHeightInPoints(30);

        int r = hr + 1;
        int first = r;
        long sTotal = 0, sOk = 0, sProg = 0, sFail = 0, sDraft = 0, sUrg = 0, sClosed = 0;
        double sDays = 0;
        for (AuditTypeStats.TypeStat t : types) {
            setStr(sh, r, 0, t.label(), st.type(t.key()));
            setStr(sh, r, 1, t.description(), st.boxText);
            setNum(sh, r, 2, t.total(), st.boxNum);
            setNum(sh, r, 3, t.sharePct(), st.boxNum);
            setNum(sh, r, 4, t.closedSuccess(), st.boxNum);
            setNum(sh, r, 5, t.inProgress(), st.boxNum);
            setNum(sh, r, 6, t.failed(), st.boxNum);
            setNum(sh, r, 7, t.draft(), st.boxNum);
            setNum(sh, r, 8, t.urgent(), st.boxNum);
            if (t.successRatePct() < 0) {
                setStr(sh, r, 9, "-", st.boxCenter);
            } else {
                setNum(sh, r, 9, t.successRatePct(), st.boxNum);
            }
            if (t.avgClosureDays() < 0) {
                setStr(sh, r, 10, "-", st.boxCenter);
            } else {
                setNum(sh, r, 10, Math.round(t.avgClosureDays() * 10) / 10.0, st.boxDec);
            }
            sTotal += t.total();
            sOk += t.closedSuccess();
            sProg += t.inProgress();
            sFail += t.failed();
            sDraft += t.draft();
            sUrg += t.urgent();
            sClosed += t.closedCount();
            if (t.avgClosureDays() >= 0) {
                sDays += t.avgClosureDays() * t.closedCount();
            }
            r++;
        }
        int last = r - 1;

        // แถวรวม
        setStr(sh, r, 0, "รวม", st.totalText);
        setStr(sh, r, 1, "", st.totalText);
        setNum(sh, r, 2, sTotal, st.totalNum);
        setNum(sh, r, 3, sTotal == 0 ? 0 : 100, st.totalNum);
        setNum(sh, r, 4, sOk, st.totalNum);
        setNum(sh, r, 5, sProg, st.totalNum);
        setNum(sh, r, 6, sFail, st.totalNum);
        setNum(sh, r, 7, sDraft, st.totalNum);
        setNum(sh, r, 8, sUrg, st.totalNum);
        if (sOk + sFail == 0) {
            setStr(sh, r, 9, "-", st.totalText);
        } else {
            setNum(sh, r, 9, Math.round(sOk * 100.0 / (sOk + sFail)), st.totalNum);
        }
        if (sClosed == 0) {
            setStr(sh, r, 10, "-", st.totalText);
        } else {
            setNum(sh, r, 10, Math.round(sDays / sClosed * 10) / 10.0, st.totalDec);
        }
        r += 1;
        setStr(sh, r, 0, "อัตราปิดสำเร็จ = ปิดสำเร็จ ÷ (ปิดสำเร็จ + ยุติ/ไม่อนุมัติ/ยกเลิก)   ·   เฉลี่ยปิด คิดจากรายการที่ปิดแล้ว", st.subtitle);

        // ---- ประเภท × ระดับผลกระทบ ----
        r += 2;
        setStr(sh, r, 0, "ประเภท × ระดับผลกระทบ", st.bold);
        r++;
        String[] ih = {"ประเภท", "ปานกลาง (MEDIUM)", "สูง (HIGH)", "ไม่ระบุ"};
        for (int i = 0; i < ih.length; i++) {
            setStr(sh, r, i == 0 ? 0 : i + 1, ih[i], st.header);
        }
        setStr(sh, r, 1, "", st.header);
        r++;
        for (AuditTypeStats.TypeStat t : types) {
            long[] c = new long[3];
            for (AuditExportRow x : rows) {
                if (!AuditTypeStats.keyOf(x).equals(t.key())) {
                    continue;
                }
                String lv = x.getImpactLevel() == null ? "" : x.getImpactLevel().name();
                switch (lv) {
                    case "MEDIUM" -> c[0]++;
                    case "HIGH" -> c[1]++;
                    default -> c[2]++;
                }
            }
            setStr(sh, r, 0, t.label(), st.type(t.key()));
            setStr(sh, r, 1, "", st.boxText);
            for (int i = 0; i < 3; i++) {
                setNum(sh, r, i + 2, c[i], st.boxNum);
            }
            r++;
        }

        // ---- กราฟจำนวน CR ต่อประเภท ----
        if (sh instanceof XSSFSheet && last >= first) {
            barChart((XSSFSheet) sh, "จำนวน CR แยกตามประเภทการเปลี่ยนแปลง", "จำนวน CR",
                    0, 2, first, last, 0, r + 1, 7, r + 20, true);
        }

        sh.createFreezePane(0, hr + 1);
        autoWidth(sh, heads.length, 2);
    }

    /* ============================== SHEET: รายละเอียด ============================== */

    private void detailSheet(Workbook wb, String sheetName, String bannerText, List<AuditExportRow> rows,
                             AuditReportModel m, Styles st, int tabRgb) {
        Sheet sh = wb.createSheet(sheetName);
        prepare(sh, tabRgb, true);

        banner(sh, 0, DETAIL_HEADERS.length - 1, bannerText + "  (" + rows.size() + " รายการ)", st.title);
        Row hr = sh.createRow(1);
        hr.setHeightInPoints(32);
        for (int i = 0; i < DETAIL_HEADERS.length; i++) {
            Cell c = hr.createCell(i);
            c.setCellValue(DETAIL_HEADERS[i]);
            c.setCellStyle(st.header);
        }

        int r = 2;
        boolean alt = false;
        for (AuditExportRow x : rows) {
            Row row = sh.createRow(r++);
            String typeKey = AuditTypeStats.keyOf(x);
            int c = 0;
            cell(row, c++, safe(x.getChangeCode()), st.body(alt, false));
            cell(row, c++, safe(x.getIncidentId()), st.body(alt, false));
            cell(row, c++, safe(x.getTitle()), st.body(alt, true));
            cell(row, c++, safe(x.getChangeReason()), st.body(alt, true));
            cell(row, c++, safe(x.getSystemName()), st.body(alt, false));
            cell(row, c++, x.getSystemInScope() == null ? "" : (x.getSystemInScope() ? "ใน scope" : "นอก scope"), st.body(alt, false));
            cell(row, c++, AuditTypeStats.label(typeKey), st.type(typeKey));
            cell(row, c++, x.getChangeCategory() == null ? "" : x.getChangeCategory().name(), st.body(alt, false));
            cell(row, c++, statusLabel(x.getStatus()), st.status(x.getStatus()));
            cell(row, c++, x.getUrgency() == null ? "" : x.getUrgency().name(), st.body(alt, false));
            cell(row, c++, x.getImpactLevel() == null ? "" : x.getImpactLevel().name(), st.body(alt, false));
            cell(row, c++, safe(x.getRequesterName()), st.body(alt, false));
            cell(row, c++, safe(x.getAssigneeNames()), st.body(alt, true));
            cell(row, c++, x.getCreatedAt() == null ? "" : x.getCreatedAt().format(DT), st.body(alt, false));
            cell(row, c++, x.getSubmittedAt() == null ? "" : x.getSubmittedAt().format(DT), st.body(alt, false));
            cell(row, c++, x.getExpectedCompletionDate() == null ? "" : x.getExpectedCompletionDate().format(D), st.body(alt, false));
            cell(row, c++, x.getClosedAt() == null ? "" : x.getClosedAt().format(DT), st.body(alt, false));
            cell(row, c++, durationDays(x), st.body(alt, false));
            cell(row, c++, safe(x.getAnalyzedByName()), st.body(alt, false));
            cell(row, c++, x.getAnalyzedAt() == null ? "" : x.getAnalyzedAt().format(DT), st.body(alt, false));
            cell(row, c++, safe(x.getReviewedByName()), st.body(alt, false));
            cell(row, c++, x.getReviewedAt() == null ? "" : x.getReviewedAt().format(DT), st.body(alt, false));
            cell(row, c++, safe(x.getReviewNote()), st.body(alt, true));
            cell(row, c++, safe(x.getApprovalSummary()), st.body(alt, true));
            cell(row, c++, safe(x.getExecutedByName()), st.body(alt, false));
            cell(row, c++, x.getExecutedAt() == null ? "" : x.getExecutedAt().format(DT), st.body(alt, false));
            cell(row, c++, safe(x.getAcknowledgedByName()), st.body(alt, false));
            cell(row, c++, x.getAcknowledgedAt() == null ? "" : x.getAcknowledgedAt().format(DT), st.body(alt, false));
            cell(row, c++, slaText(x, m), st.body(alt, false));
            alt = !alt;
        }
        sh.createFreezePane(1, 2);
        sh.setAutoFilter(new CellRangeAddress(1, Math.max(1, r - 1), 0, DETAIL_HEADERS.length - 1));
        autoWidth(sh, DETAIL_HEADERS.length, 1);
        // คอลัมน์ข้อความยาว: จำกัดความกว้าง (autoWidth จำกัด 60 อยู่แล้ว) ให้ wrap ต่อ
        sh.setColumnWidth(COL_TITLE, Math.min(sh.getColumnWidth(COL_TITLE), 40 * 256));
        sh.setColumnWidth(COL_REASON, Math.min(sh.getColumnWidth(COL_REASON), 40 * 256));
        sh.setColumnWidth(COL_REVIEW_NOTE, Math.min(sh.getColumnWidth(COL_REVIEW_NOTE), 40 * 256));
    }

    private String durationDays(AuditExportRow x) {
        if (x.getCreatedAt() == null || x.getClosedAt() == null) {
            return "";
        }
        long days = ChronoUnit.DAYS.between(x.getCreatedAt().toLocalDate(), x.getClosedAt().toLocalDate());
        return String.valueOf(Math.max(0, days));
    }

    /** อยู่ใน SLA หรือไม่ (ใช่/ไม่ใช่) — เฉพาะรายการที่ปิดแล้ว */
    private String slaText(AuditExportRow x, AuditReportModel m) {
        if (x.getCreatedAt() == null || x.getClosedAt() == null) {
            return "";
        }
        int target = (x.getUrgency() == UrgencyLevel.URGENT) ? m.getSlaUrgentDays() : m.getSlaNonUrgentDays();
        long days = ChronoUnit.DAYS.between(x.getCreatedAt().toLocalDate(), x.getClosedAt().toLocalDate());
        return days <= target ? "ใช่" : "ไม่ใช่";
    }

    /* ============================== SHEET: ผู้มีส่วนร่วม ============================== */

    private void peopleSheet(Workbook wb, AuditReportModel m, Styles st) {
        Sheet sh = wb.createSheet("ผู้มีส่วนร่วม");
        prepare(sh, 0x0891B2, false);
        banner(sh, 0, 4, "ผู้มีส่วนร่วมมากที่สุด (Top 5)", st.title);

        int start = 2;
        setStr(sh, start, 0, "ผู้ยื่นคำขอ", st.header);
        setStr(sh, start, 1, "จำนวน CR", st.header);
        int r = start + 1;
        if (m.getTopRequesters() != null) {
            for (var g : m.getTopRequesters()) {
                setStr(sh, r, 0, safe(g.getLabel()), st.boxText);
                setNum(sh, r, 1, g.getCount(), st.boxNum);
                r++;
            }
        }
        setStr(sh, start, 3, "ผู้รับผิดชอบ", st.header);
        setStr(sh, start, 4, "จำนวนงาน", st.header);
        int r2 = start + 1;
        if (m.getTopAssignees() != null) {
            for (var g : m.getTopAssignees()) {
                setStr(sh, r2, 3, safe(g.getLabel()), st.boxText);
                setNum(sh, r2, 4, g.getCount(), st.boxNum);
                r2++;
            }
        }
        autoWidth(sh, 5, 1);
    }

    /* ============================== CHART ============================== */

    private void barChart(XSSFSheet sh, String title, String seriesTitle, int labelCol, int valueCol,
                          int firstRow, int lastRow, int col1, int row1, int col2, int row2, boolean varyColors) {
        try {
            XSSFDrawing drawing = sh.createDrawingPatriarch();
            XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, col1, row1, col2, row2);
            XSSFChart chart = drawing.createChart(anchor);
            chart.setTitleText(title);
            chart.setTitleOverlay(false);

            XDDFCategoryAxis cat = chart.createCategoryAxis(AxisPosition.BOTTOM);
            XDDFValueAxis val = chart.createValueAxis(AxisPosition.LEFT);
            val.setCrosses(AxisCrosses.AUTO_ZERO);

            XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromNumericCellRange(
                    sh, new CellRangeAddress(firstRow, lastRow, valueCol, valueCol));
            XDDFDataSource<String> cats = XDDFDataSourcesFactory.fromStringCellRange(
                    sh, new CellRangeAddress(firstRow, lastRow, labelCol, labelCol));

            XDDFBarChartData data = (XDDFBarChartData) chart.createData(ChartTypes.BAR, cat, val);
            data.setBarDirection(BarDirection.COL);
            if (varyColors) {
                data.setVaryColors(true);
            }
            XDDFBarChartData.Series series = (XDDFBarChartData.Series) data.addSeries(cats, values);
            series.setTitle(seriesTitle, null);
            chart.plot(data);
        } catch (Exception ex) {
            // ถ้า environment ของ POI ไม่รองรับ chart จะไม่ทำให้ export ล้มเหลว — ข้ามไป
        }
    }

    /* ============================== LOW-LEVEL HELPERS ============================== */

    /** ตั้งค่าชีต: tab color, พิมพ์แนวนอน fit-to-width, ซ่อน gridline */
    private void prepare(Sheet sh, int tabRgb, boolean landscape) {
        if (sh instanceof XSSFSheet xs) {
            xs.setTabColor(color(tabRgb));
        }
        sh.setDisplayGridlines(false);
        sh.setFitToPage(true);
        sh.getPrintSetup().setLandscape(landscape);
        sh.getPrintSetup().setFitWidth((short) 1);
        sh.getPrintSetup().setFitHeight((short) 0);
    }

    private void banner(Sheet sh, int rowIdx, int lastCol, String text, CellStyle style) {
        Row row = sh.createRow(rowIdx);
        row.setHeightInPoints(32);
        for (int i = 0; i <= lastCol; i++) {
            Cell c = row.createCell(i);
            c.setCellStyle(style);
        }
        row.getCell(0).setCellValue(text);
        sh.addMergedRegion(new CellRangeAddress(rowIdx, rowIdx, 0, lastCol));
    }

    private void cell(Row row, int idx, String val, CellStyle style) {
        Cell c = row.createCell(idx);
        c.setCellValue(val == null ? "" : val);
        if (style != null) {
            c.setCellStyle(style);
        }
    }

    private void setStr(Sheet sh, int r, int c, String val, CellStyle style) {
        Row row = sh.getRow(r) == null ? sh.createRow(r) : sh.getRow(r);
        Cell cell = row.createCell(c);
        cell.setCellValue(val == null ? "" : val);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private void setNum(Sheet sh, int r, int c, double val, CellStyle style) {
        Row row = sh.getRow(r) == null ? sh.createRow(r) : sh.getRow(r);
        Cell cell = row.createCell(c);
        cell.setCellValue(val);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    /** ปรับความกว้างคอลัมน์ตามเนื้อหา (นับตั้งแต่ firstRow เพื่อไม่ให้แบนเนอร์ดันความกว้าง) */
    private void autoWidth(Sheet sh, int cols, int firstRow) {
        double[] max = new double[cols];
        for (Row row : sh) {
            if (row.getRowNum() < firstRow) {
                continue;
            }
            for (int i = 0; i < cols; i++) {
                Cell c = row.getCell(i);
                if (c != null && c.getCellType() == CellType.STRING) {
                    max[i] = Math.max(max[i], weightedLen(c.getStringCellValue()));
                }
            }
        }
        for (int i = 0; i < cols; i++) {
            int chars = (int) Math.min(60, Math.max(12, Math.ceil(max[i] * 1.05) + 2));
            sh.setColumnWidth(i, chars * 256);
        }
    }

    /** นับความยาวแบบถ่วงน้ำหนัก (อักษรไทยกว้างกว่าอังกฤษเล็กน้อยในฟอนต์สัดส่วน) */
    private double weightedLen(String s) {
        double w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            w += (c >= 0x0E00 && c <= 0x0E7F) ? 1.0 : 0.95;
        }
        return w;
    }

    private static XSSFColor color(int rgb) {
        return new XSSFColor(new byte[]{(byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb}, null);
    }

    /** ผสมสีกับสีขาว (ratio 0..1 ยิ่งน้อยยิ่งจาง) */
    private static int tint(int rgb, double ratio) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r = (int) Math.round(255 - (255 - r) * ratio);
        g = (int) Math.round(255 - (255 - g) * ratio);
        b = (int) Math.round(255 - (255 - b) * ratio);
        return (r << 16) | (g << 8) | b;
    }

    private String statusLabel(ChangeStatus s) {
        if (s == null) {
            return "";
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

    private int statusRgb(ChangeStatus s) {
        return switch (s) {
            case DRAFT -> 0xE2E8F0;
            case SUBMITTED -> 0xDBEAFE;
            case SCREENING -> 0xFEF3C7;
            case PENDING_REVIEW -> 0xFFEDD5;
            case PENDING_APPROVAL -> 0xEDE9FE;
            case APPROVED -> 0xD1FAE5;
            case REJECTED -> 0xFEE2E2;
            case IN_PROGRESS -> 0xEDE9FE;
            case EXECUTION_FAILED -> 0xFFEDD5;
            case MONITORING -> 0xCFFAFE;
            case CLOSED_SUCCESS -> 0xA7F3D0;
            case CLOSED_FAILED -> 0xFEE2E2;
            case CANCELLED -> 0xE2E8F0;
            case CAB_MEETING_SCHEDULED -> 0xDBEAFE;
            case CAB_ANALYZING -> 0xFEF3C7;
            case PLAN_PREPARATION -> 0xFFEDD5;
            case CAB_REVIEW -> 0xEDE9FE;
            case IMPLEMENTING -> 0xEDE9FE;
            case ROLLED_BACK -> 0xFFEDD5;
            case AWAITING_CAB_ACK -> 0xCFFAFE;
            case EMERGENCY_ASSIGNED -> 0xFFE4E6;
            case AWAITING_ACK -> 0xE0F2FE;
        };
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    /* ============================== STYLES (cache) ============================== */

    /** รวมสไตล์ทั้งหมดไว้ที่เดียว สร้างครั้งเดียวต่อ workbook (กัน style ล้นเกินขีดจำกัดของ Excel) */
    private final class Styles {
        final Workbook wb;
        final CellStyle header;
        final CellStyle bold;
        final CellStyle title;
        final CellStyle subtitle;
        final CellStyle boxText;
        final CellStyle boxNum;
        final CellStyle boxDec;
        final CellStyle boxCenter;
        final CellStyle totalText;
        final CellStyle totalNum;
        final CellStyle totalDec;
        private final Map<String, CellStyle> cache = new HashMap<>();

        Styles(Workbook wb) {
            this.wb = wb;
            this.header = headerStyle();
            this.bold = boldStyle();
            this.title = titleStyle();
            this.subtitle = subtitleStyle();
            this.boxText = bordered(false, null, false, false);
            this.boxNum = bordered(true, "#,##0", false, false);
            this.boxDec = bordered(true, "0.0", false, false);
            this.boxCenter = bordered(false, null, false, true);
            this.totalText = bordered(false, null, true, false);
            this.totalNum = bordered(true, "#,##0", true, false);
            this.totalDec = bordered(true, "0.0", true, false);
        }

        CellStyle body(boolean alt, boolean wrap) {
            return cache.computeIfAbsent("body:" + alt + ":" + wrap, k -> {
                XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
                if (alt) {
                    s.setFillForegroundColor(color(BAND));
                    s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                }
                s.setWrapText(wrap);
                s.setVerticalAlignment(VerticalAlignment.TOP);
                thin(s);
                return s;
            });
        }

        /** ช่องประเภท: ตัวหนา สีประจำประเภท พื้นจาง */
        CellStyle type(String key) {
            return cache.computeIfAbsent("type:" + key, k -> {
                XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
                XSSFFont f = (XSSFFont) wb.createFont();
                f.setBold(true);
                f.setColor(color(AuditTypeStats.rgb(key)));
                s.setFont(f);
                s.setFillForegroundColor(color(tint(AuditTypeStats.rgb(key), 0.14)));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setVerticalAlignment(VerticalAlignment.TOP);
                thin(s);
                return s;
            });
        }

        CellStyle status(ChangeStatus status) {
            if (status == null) {
                return body(false, false);
            }
            return cache.computeIfAbsent("status:" + status.name(), k -> {
                XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
                s.setFillForegroundColor(color(statusRgb(status)));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setVerticalAlignment(VerticalAlignment.TOP);
                thin(s);
                return s;
            });
        }

        private CellStyle headerStyle() {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            XSSFFont f = (XSSFFont) wb.createFont();
            f.setBold(true);
            f.setColor(color(0xFFFFFF));
            s.setFont(f);
            s.setFillForegroundColor(color(BRAND));
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setAlignment(HorizontalAlignment.CENTER);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            s.setWrapText(true);
            s.setBorderBottom(BorderStyle.MEDIUM);
            s.setBottomBorderColor(color(0x7C3AED));
            return s;
        }

        private CellStyle boldStyle() {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            XSSFFont f = (XSSFFont) wb.createFont();
            f.setBold(true);
            f.setColor(color(BRAND));
            s.setFont(f);
            return s;
        }

        private CellStyle titleStyle() {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            XSSFFont f = (XSSFFont) wb.createFont();
            f.setBold(true);
            f.setFontHeightInPoints((short) 15);
            f.setColor(color(0xFFFFFF));
            s.setFont(f);
            s.setFillForegroundColor(color(BRAND));
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setAlignment(HorizontalAlignment.LEFT);
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            s.setIndention((short) 1);
            return s;
        }

        private CellStyle subtitleStyle() {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            XSSFFont f = (XSSFFont) wb.createFont();
            f.setItalic(true);
            f.setFontHeightInPoints((short) 10);
            f.setColor(color(MUTED));
            s.setFont(f);
            return s;
        }

        private CellStyle bordered(boolean number, String fmt, boolean total, boolean center) {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            thin(s);
            if (fmt != null) {
                s.setDataFormat(wb.createDataFormat().getFormat(fmt));
            }
            if (number) {
                s.setAlignment(HorizontalAlignment.RIGHT);
            }
            if (center) {
                s.setAlignment(HorizontalAlignment.CENTER);
            }
            if (total) {
                XSSFFont f = (XSSFFont) wb.createFont();
                f.setBold(true);
                f.setColor(color(INK));
                s.setFont(f);
                s.setFillForegroundColor(color(LIGHT));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            s.setVerticalAlignment(VerticalAlignment.CENTER);
            return s;
        }

        private void thin(XSSFCellStyle s) {
            s.setBorderTop(BorderStyle.THIN);
            s.setBorderBottom(BorderStyle.THIN);
            s.setBorderLeft(BorderStyle.THIN);
            s.setBorderRight(BorderStyle.THIN);
            XSSFColor bc = color(BORDER);
            s.setTopBorderColor(bc);
            s.setBottomBorderColor(bc);
            s.setLeftBorderColor(bc);
            s.setRightBorderColor(bc);
        }
    }
}