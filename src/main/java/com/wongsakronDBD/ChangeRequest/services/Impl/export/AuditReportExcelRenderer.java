package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.BarDirection;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.XDDFBarChartData;
import org.apache.poi.xddf.usermodel.chart.XDDFCategoryAxis;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFNumericalDataSource;
import org.apache.poi.xddf.usermodel.chart.XDDFValueAxis;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * สร้างไฟล์ Excel (.xlsx) ของรายงานย้อนหลัง (Apache POI)
 * - Sheet "สรุป" (2 column block + bar chart) + Sheet "รายละเอียดทั้งหมด" (มี autoFilter)
 * - freeze header, weighted auto width (รองรับอักษรไทย), ระบายสีสถานะตาม badge เดิม
 */
@Component
public class AuditReportExcelRenderer {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("d/M/yyyy HH:mm");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("d/M/yyyy");

    private static final String[] DETAIL_HEADERS = {
            "เลขที่คำขอ", "Incident ID", "หัวข้อ", "เหตุผล", "ระบบ", "ประเภท", "หมวด (HW/App)", "สถานะ", "ความเร่งด่วน", "ระดับผลกระทบ",
            "ผู้ยื่นคำขอ", "ผู้รับผิดชอบ", "วันที่สร้าง", "วันที่ส่ง", "วันที่คาดว่าจะเสร็จ", "วันที่ปิด", "ระยะเวลาดำเนินการ (วัน)",
            "ผู้วิเคราะห์", "วันที่วิเคราะห์", "ผู้ลงนามทบทวน", "วันที่ลงนามทบทวน", "บันทึกทบทวน",
            "การอนุมัติ", "ผู้ดำเนินการ", "วันที่ดำเนินการ", "ผู้ลงนามรับทราบ", "วันที่รับทราบ", "อยู่ใน SLA หรือไม่"
    };

    private static final int SYSTEMS_COL_LABEL = 3; // D
    private static final int SYSTEMS_COL_VALUE = 4; // E

    public byte[] render(AuditReportModel m) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle header = headerStyle(wb);
            CellStyle bold = boldStyle(wb);
            Map<String, CellStyle> statusStyles = new LinkedHashMap<>();

            summarySheet(wb, m, header, bold);
            detailSheet(wb, m, header, statusStyles);
            boolean hasReq = m.isIncludeRequesters() && m.getTopRequesters() != null && !m.getTopRequesters().isEmpty();
            boolean hasAsg = m.isIncludeAssignees() && m.getTopAssignees() != null && !m.getTopAssignees().isEmpty();
            if (hasReq || hasAsg) {
                peopleSheet(wb, m, header, bold);
            }

            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("สร้างไฟล์ Excel รายงานไม่สำเร็จ: " + ex.getMessage(), ex);
        }
    }

    private void peopleSheet(Workbook wb, AuditReportModel m, CellStyle header, CellStyle bold) {
        Sheet sh = wb.createSheet("ผู้มีส่วนร่วม");
        Row t = sh.createRow(0);
        t.setHeightInPoints(24);
        Cell tc = t.createCell(0);
        tc.setCellValue("ผู้มีส่วนร่วมมากที่สุด (Top 5)");
        tc.setCellStyle(titleStyle(wb));
        sh.addMergedRegion(new CellRangeAddress(0, 0, 0, 3));

        int start = 2;
        setHdr(sh, start, 0, "ผู้ยื่นคำขอ", header);
        setHdr(sh, start, 1, "จำนวน CR", header);
        int r = start + 1;
        if (m.getTopRequesters() != null) {
            for (var g : m.getTopRequesters()) {
                setStr(sh, r, 0, safe(g.getLabel()), borderedStyle(wb));
                Row row = sh.getRow(r);
                Cell vc = row.createCell(1);
                vc.setCellValue(g.getCount());
                vc.setCellStyle(borderedNumStyle(wb));
                r++;
            }
        }
        setHdr(sh, start, 3, "ผู้รับผิดชอบ", header);
        setHdr(sh, start, 4, "จำนวนงาน", header);
        int r2 = start + 1;
        if (m.getTopAssignees() != null) {
            for (var g : m.getTopAssignees()) {
                setStr(sh, r2, 3, safe(g.getLabel()), borderedStyle(wb));
                Row row = sh.getRow(r2);
                Cell vc = row.createCell(4);
                vc.setCellValue(g.getCount());
                vc.setCellStyle(borderedNumStyle(wb));
                r2++;
            }
        }
        autoWidth(sh, 5);
    }

    private void summarySheet(Workbook wb, AuditReportModel m, CellStyle header, CellStyle bold) {
        Sheet sh = wb.createSheet("สรุป");
        CellStyle title = titleStyle(wb);
        CellStyle box = borderedStyle(wb);
        CellStyle num = borderedNumStyle(wb);

        Row t = sh.createRow(0);
        t.setHeightInPoints(28);
        Cell tc = t.createCell(0);
        tc.setCellValue("รายงานสรุปการเปลี่ยนแปลงระบบ (Change Request)");
        tc.setCellStyle(title);
        sh.addMergedRegion(new CellRangeAddress(0, 0, 0, 5));

        setStr(sh, 2, 0, "ช่วงเวลาที่ครอบคลุม", bold);
        setStr(sh, 2, 1, safe(m.getRangeLabel()));
        setStr(sh, 3, 0, "ตัวกรองที่ใช้", bold);
        setStr(sh, 3, 1, safe(m.getFilterLabel()));
        setStr(sh, 4, 0, "วันที่ออกรายงาน", bold);
        setStr(sh, 4, 1, m.getGeneratedAt() == null ? "-" : m.getGeneratedAt().format(DT));

        int start = 6;

        // ---- left block: ตัวชี้วัด / ค่า ----
        setHdr(sh, start, 0, "ตัวชี้วัด", header);
        setHdr(sh, start, 1, "ค่า", header);
        long total = m.getSummary() == null ? 0 : m.getSummary().getTotal();
        long cs = m.getSummary() == null ? 0 : m.getSummary().getClosedSuccess();
        long ip = m.getSummary() == null ? 0 : m.getSummary().getInProgress();
        long failed = m.getSummary() == null ? 0 : (m.getSummary().getClosedFailed() + m.getSummary().getRejected() + m.getSummary().getCancelled());
        long draft = m.getSummary() == null ? 0 : m.getSummary().getDraft();

        int r = start + 1;
        r = metric(sh, r, "จำนวน CR ทั้งหมด", String.valueOf(total), box);
        r = metric(sh, r, "ปิดสำเร็จ", String.valueOf(cs), box);
        r = metric(sh, r, "กำลังดำเนินการ", String.valueOf(ip), box);
        r = metric(sh, r, "ยุติ/ไม่อนุมัติ/ยกเลิก", String.valueOf(failed), box);
        r = metric(sh, r, "ร่าง", String.valueOf(draft), box);
        r = metric(sh, r, "อัตราความสำเร็จ (%)", String.valueOf(m.getSuccessRatePct()), box);
        r = metric(sh, r, "ระยะเวลาเฉลี่ยในการปิด CR (วัน)", String.valueOf(Math.round(m.getAvgClosureDays() * 10) / 10.0), box);
        if (m.getSlaEvaluated() > 0) {
            int slaPct = (int) Math.round(m.getSlaOnTime() * 100.0 / m.getSlaEvaluated());
            r = metric(sh, r, "ปิดภายใน SLA (%) — เร่งด่วน ≤ " + m.getSlaUrgentDays() + " วัน / ไม่เร่งด่วน ≤ " + m.getSlaNonUrgentDays() + " วัน", String.valueOf(slaPct), box);
            r = metric(sh, r, "เกิน SLA (รายการ)", String.valueOf(m.getSlaOverdue()), box);
        }
        r = metric(sh, r, "เร่งด่วน", String.valueOf(m.getUrgent()), box);
        r = metric(sh, r, "ไม่เร่งด่วน", String.valueOf(m.getNonUrgent()), box);
        if (m.getSummary() != null && m.getSummary().getPrevFrom() != null) {
            r = metric(sh, r, "จำนวนช่วงก่อนหน้า", String.valueOf(m.getSummary().getPrevTotal()), box);
            r = metric(sh, r, "ช่วงก่อนหน้า", m.getSummary().getPrevFrom().format(D) + " – " + m.getSummary().getPrevTo().format(D), box);
        }

        // ---- right block: ระบบ / จำนวน CR ----
        setHdr(sh, start, SYSTEMS_COL_LABEL, "ระบบ", header);
        setHdr(sh, start, SYSTEMS_COL_VALUE, "จำนวน CR", header);
        int rs = start + 1;
        List<com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto> tops = m.getTopSystems() == null ? List.of() : m.getTopSystems();
        for (var g : tops) {
            Row row = sh.getRow(rs) == null ? sh.createRow(rs) : sh.getRow(rs);
            Cell lc = row.createCell(SYSTEMS_COL_LABEL);
            lc.setCellValue(safe(g.getLabel()));
            lc.setCellStyle(box);
            Cell vc = row.createCell(SYSTEMS_COL_VALUE);
            vc.setCellValue(g.getCount());
            vc.setCellStyle(num);
            rs++;
        }
        int sysFirst = start + 1;
        int sysLast = rs - 1;
        if (sysLast >= sysFirst && sh instanceof XSSFSheet) {
            addBarChart((XSSFSheet) sh, sysFirst, sysLast);
        }

        sh.createFreezePane(0, 1);
        autoWidth(sh, SYSTEMS_COL_VALUE + 1);
    }

    private int metric(Sheet sh, int r, String label, String value, CellStyle box) {
        Row row = sh.getRow(r) == null ? sh.createRow(r) : sh.getRow(r);
        Cell lc = row.createCell(0);
        lc.setCellValue(label);
        lc.setCellStyle(box);
        Cell vc = row.createCell(1);
        vc.setCellValue(value);
        vc.setCellStyle(box);
        return r + 1;
    }

    private void addBarChart(XSSFSheet sh, int firstRow, int lastRow) {
        try {
            XSSFDrawing drawing = sh.createDrawingPatriarch();
            XSSFClientAnchor anchor = drawing.createAnchor(0, 0, 0, 0, 6, 4, 15, 22);
            XSSFChart chart = drawing.createChart(anchor);
            chart.setTitleText("จำนวน CR แยกตามระบบ");
            chart.setTitleOverlay(false);

            XDDFCategoryAxis cat = chart.createCategoryAxis(AxisPosition.BOTTOM);
            XDDFValueAxis val = chart.createValueAxis(AxisPosition.LEFT);
            val.setCrosses(org.apache.poi.xddf.usermodel.chart.AxisCrosses.AUTO_ZERO);

            XDDFNumericalDataSource<Double> values = XDDFDataSourcesFactory.fromNumericCellRange(
                    sh, new CellRangeAddress(firstRow, lastRow, SYSTEMS_COL_VALUE, SYSTEMS_COL_VALUE));
            org.apache.poi.xddf.usermodel.chart.XDDFDataSource<String> cats = XDDFDataSourcesFactory.fromStringCellRange(
                    sh, new CellRangeAddress(firstRow, lastRow, SYSTEMS_COL_LABEL, SYSTEMS_COL_LABEL));

            XDDFBarChartData data = (XDDFBarChartData) chart.createData(ChartTypes.BAR, cat, val);
            data.setBarDirection(BarDirection.COL);
            XDDFBarChartData.Series series = (XDDFBarChartData.Series) data.addSeries(cats, values);
            series.setTitle("จำนวน CR", null);
            chart.plot(data);
        } catch (Exception ex) {
            // ถ้า environment ของ POI ไม่รองรับ chart จะไม่ทำให้ export ล้มเหลว — ข้ามไป
        }
    }

    private void detailSheet(Workbook wb, AuditReportModel m, CellStyle header, Map<String, CellStyle> statusStyles) {
        Sheet sh = wb.createSheet("รายละเอียดทั้งหมด");
        Row hr = sh.createRow(0);
        for (int i = 0; i < DETAIL_HEADERS.length; i++) {
            Cell c = hr.createCell(i);
            c.setCellValue(DETAIL_HEADERS[i]);
            c.setCellStyle(header);
        }
        int r = 1;
        CellStyle band = bandStyle(wb);
        boolean alt = false;
        for (AuditExportRow x : (m.getRows() == null ? List.<AuditExportRow>of() : m.getRows())) {
            Row row = sh.createRow(r++);
            CellStyle base = alt ? band : null;
            int c = 0;
            cell(row, c++, safe(x.getChangeCode()), base);
            cell(row, c++, safe(x.getIncidentId()), base);
            cell(row, c++, safe(x.getTitle()), base);
            cell(row, c++, safe(x.getChangeReason()), base);
            cell(row, c++, safe(x.getSystemName()), base);
            cell(row, c++, x.getChangeType() == null ? "" : x.getChangeType().name(), base);
            cell(row, c++, x.getChangeCategory() == null ? "" : x.getChangeCategory().name(), base);
            cell(row, c++, statusLabel(x.getStatus()), statusStyle(wb, statusStyles, x.getStatus()));
            cell(row, c++, x.getUrgency() == null ? "" : x.getUrgency().name(), base);
            cell(row, c++, x.getImpactLevel() == null ? "" : x.getImpactLevel().name(), base);
            cell(row, c++, safe(x.getRequesterName()), base);
            cell(row, c++, safe(x.getAssigneeNames()), base);
            cell(row, c++, x.getCreatedAt() == null ? "" : x.getCreatedAt().format(DT), base);
            cell(row, c++, x.getSubmittedAt() == null ? "" : x.getSubmittedAt().format(DT), base);
            cell(row, c++, x.getExpectedCompletionDate() == null ? "" : x.getExpectedCompletionDate().format(D), base);
            cell(row, c++, x.getClosedAt() == null ? "" : x.getClosedAt().format(DT), base);
            cell(row, c++, durationDays(x), base);
            cell(row, c++, safe(x.getAnalyzedByName()), base);
            cell(row, c++, x.getAnalyzedAt() == null ? "" : x.getAnalyzedAt().format(DT), base);
            cell(row, c++, safe(x.getReviewedByName()), base);
            cell(row, c++, x.getReviewedAt() == null ? "" : x.getReviewedAt().format(DT), base);
            cell(row, c++, safe(x.getReviewNote()), base);
            cell(row, c++, safe(x.getApprovalSummary()), base);
            cell(row, c++, safe(x.getExecutedByName()), base);
            cell(row, c++, x.getExecutedAt() == null ? "" : x.getExecutedAt().format(DT), base);
            cell(row, c++, safe(x.getAcknowledgedByName()), base);
            cell(row, c++, x.getAcknowledgedAt() == null ? "" : x.getAcknowledgedAt().format(DT), base);
            cell(row, c++, slaText(x, m), base);
            alt = !alt;
        }
        sh.createFreezePane(0, 1);
        sh.setAutoFilter(new CellRangeAddress(0, Math.max(0, r - 1), 0, DETAIL_HEADERS.length - 1));
        autoWidth(sh, DETAIL_HEADERS.length);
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
        int target = (x.getUrgency() == com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel.URGENT)
                ? m.getSlaUrgentDays() : m.getSlaNonUrgentDays();
        long days = ChronoUnit.DAYS.between(x.getCreatedAt().toLocalDate(), x.getClosedAt().toLocalDate());
        return days <= target ? "ใช่" : "ไม่ใช่";
    }

    /* ---------- helpers ---------- */

    private void cell(Row row, int idx, String val) {
        cell(row, idx, val, null);
    }

    private void cell(Row row, int idx, String val, CellStyle style) {
        Cell c = row.createCell(idx);
        c.setCellValue(val == null ? "" : val);
        if (style != null) {
            c.setCellStyle(style);
        }
    }

    private void setStr(Sheet sh, int r, int c, String val) {
        setStr(sh, r, c, val, null);
    }

    private void setStr(Sheet sh, int r, int c, String val, CellStyle style) {
        Row row = sh.getRow(r) == null ? sh.createRow(r) : sh.getRow(r);
        Cell cell = row.createCell(c);
        cell.setCellValue(val == null ? "" : val);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }

    private void setNum(Sheet sh, int r, int c, double val) {
        Row row = sh.getRow(r) == null ? sh.createRow(r) : sh.getRow(r);
        row.createCell(c).setCellValue(val);
    }

    private void setHdr(Sheet sh, int r, int c, String val, CellStyle header) {
        setStr(sh, r, c, val, header);
    }

    private CellStyle headerStyle(Workbook wb) {
        XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(true);
        f.setColor(org.apache.poi.ss.usermodel.IndexedColors.WHITE.getIndex());
        s.setFont(f);
        s.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 0x4F, (byte) 0x46, (byte) 0xE5}, null));
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s.setBorderBottom(BorderStyle.THIN);
        s.setAlignment(HorizontalAlignment.CENTER);
        return s;
    }

    private CellStyle boldStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(true);
        s.setFont(f);
        return s;
    }

    private CellStyle titleStyle(Workbook wb) {
        XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
        Font f = wb.createFont();
        f.setBold(true);
        f.setFontHeightInPoints((short) 14);
        f.setColor(IndexedColors.WHITE.getIndex());
        s.setFont(f);
        s.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 0x4F, (byte) 0x46, (byte) 0xE5}, null));
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        s.setAlignment(HorizontalAlignment.LEFT);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        return s;
    }

    private CellStyle borderedStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        thinBorder(s);
        return s;
    }

    private CellStyle borderedNumStyle(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        thinBorder(s);
        s.setDataFormat(wb.createDataFormat().getFormat("#,##0"));
        s.setAlignment(HorizontalAlignment.RIGHT);
        return s;
    }

    private CellStyle bandStyle(Workbook wb) {
        XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
        s.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 0xF7, (byte) 0xF8, (byte) 0xFE}, null));
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return s;
    }

    private void thinBorder(CellStyle s) {
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
    }

    private CellStyle statusStyle(Workbook wb, Map<String, CellStyle> cache, ChangeStatus status) {
        if (status == null) {
            return null;
        }
        return cache.computeIfAbsent(status.name(), k -> {
            XSSFCellStyle s = (XSSFCellStyle) wb.createCellStyle();
            s.setFillForegroundColor(new XSSFColor(statusColor(status), null));
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            return s;
        });
    }

    private byte[] statusColor(ChangeStatus s) {
        return switch (s) {
            case DRAFT -> rgb(0xE2, 0xE8, 0xF0);
            case SUBMITTED -> rgb(0xDB, 0xEA, 0xFE);
            case SCREENING -> rgb(0xFE, 0xF3, 0xC7);
            case PENDING_REVIEW -> rgb(0xFF, 0xED, 0xD5);
            case PENDING_APPROVAL -> rgb(0xED, 0xE9, 0xFE);
            case APPROVED -> rgb(0xD1, 0xFA, 0xE5);
            case REJECTED -> rgb(0xFE, 0xE2, 0xE2);
            case IN_PROGRESS -> rgb(0xED, 0xE9, 0xFE);
            case EXECUTION_FAILED -> rgb(0xFF, 0xED, 0xD5);
            case MONITORING -> rgb(0xCF, 0xFA, 0xFE);
            case CLOSED_SUCCESS -> rgb(0xA7, 0xF3, 0xD0);
            case CLOSED_FAILED -> rgb(0xFE, 0xE2, 0xE2);
            case CANCELLED -> rgb(0xE2, 0xE8, 0xF0);
        };
    }

    private byte[] rgb(int r, int g, int b) {
        return new byte[]{(byte) r, (byte) g, (byte) b};
    }

    private void autoWidth(Sheet sh, int cols) {
        double[] max = new double[cols];
        for (Row row : sh) {
            for (int i = 0; i < cols; i++) {
                Cell c = row.getCell(i);
                if (c != null && c.getCellType() == org.apache.poi.ss.usermodel.CellType.STRING) {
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
        };
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }
}
