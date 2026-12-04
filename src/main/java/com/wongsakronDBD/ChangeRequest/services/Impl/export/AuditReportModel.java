package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditGroupDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditItemDto;
import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditSummaryDto;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * โมเดลข้อมูลสำหรับ export รายงาน (ใช้ร่วมกันทั้ง PDF และ Excel)
 * เป็น pure data — สร้างไฟล์ได้โดยไม่ต้องพึ่ง DB (สำหรับ sample/test)
 */
@Getter
@Setter
public class AuditReportModel {

    /** บรรทัดสรุปตัวกรอง เช่น "ระบบ: ทั้งหมด | สถานะ: ทั้งหมด | ปี: 2026" */
    private String filterLabel;

    /** ช่วงเวลาที่ครอบคลุม (ข้อความ) เช่น "1/1/2026 – 31/12/2026" หรือ "ทั้งหมด" */
    private String rangeLabel;

    private LocalDateTime generatedAt;

    private AuditSummaryDto summary;

    /** อัตราความสำเร็จ (%) = ปิดสำเร็จ / (ทั้งหมด - ร่าง) */
    private int successRatePct;

    private long urgent;
    private long nonUrgent;

    /** ระยะเวลาเฉลี่ยในการปิด CR (วัน) — เฉพาะรายการที่มีวันที่สร้าง + วันที่ปิด */
    private double avgClosureDays;

    /** ระบบที่มีการเปลี่ยนแปลงมากที่สุด (Top N) */
    private List<AuditGroupDto> topSystems = new ArrayList<>();

    /** จำนวน CR ต่อเดือน (สำหรับกราฟแนวโน้ม) */
    private List<MonthBucket> months = new ArrayList<>();

    /** รายการสำหรับตารางใน PDF */
    private List<AuditItemDto> items = new ArrayList<>();

    /** รายละเอียดเต็มสำหรับ Excel */
    private List<AuditExportRow> rows = new ArrayList<>();

    /** จำนวนแถวที่ถูกตัดออกจากตาราง PDF (ถ้ามี) */
    private int truncatedCount;

    // ----- ตัวเลือกการแสดงผล (เปิด/ปิดได้) -----
    /** แสดงหน้าสารบัญเมื่อรายงานยาว (> 3 หน้า) */
    private boolean includeToc = true;
    /** แสดง watermark ทุกหน้า (ปิดเริ่มต้น — ตามคำขอให้เอา watermark ออก) */
    private boolean includeWatermark = false;
    /** ข้อความ watermark */
    private String watermarkText = "CONFIDENTIAL - สำหรับผู้บริหาร";

    // ----- M2: Bottleneck + SLA -----
    /** ระยะเวลาเฉลี่ยแต่ละขั้นตอน (เรียงจากมาก→น้อย) — ว่าง = ไม่มีข้อมูลพอ */
    private List<BottleneckPhase> bottleneck = new ArrayList<>();

    /** เป้า SLA (วัน) แยกตามความเร่งด่วน */
    private int slaUrgentDays = 3;
    private int slaNonUrgentDays = 10;
    /** จำนวน CR ที่ปิดแล้วและประเมิน SLA ได้ */
    private long slaEvaluated;
    /** จำนวนที่ปิดภายใน SLA / เกิน SLA */
    private long slaOnTime;
    private long slaOverdue;

    // ----- M3: Risk ranking + Rollback + Narrative + prev-by-status -----
    /** สรุปอัตโนมัติเป็น bullet (โชว์ต้น Executive Summary) */
    private List<String> narrative = new ArrayList<>();
    /** ระบบที่มีอัตรายุติ/ไม่สำเร็จสูงสุด */
    private List<RiskSystem> riskSystems = new ArrayList<>();
    /** จำนวน rollback รวม (ในช่วงที่กรอง) + อัตราเทียบ CR ทั้งหมด */
    private long rollbackTotal;
    private int rollbackRatePct;
    private List<AuditGroupDto> rollbackBySystem = new ArrayList<>();

    /** ค่าช่วงก่อนหน้าแยกตามกลุ่มสถานะ (สำหรับลูกศร trend ต่อ KPI) */
    private long prevClosedSuccess;
    private long prevInProgress;
    private long prevFailed;

    // ----- M4: optional features (flag-gated) -----
    private boolean includeRequesters = true;
    private boolean includeAssignees = true;
    private boolean includeHeatmap = true;
    private boolean includePrevCompare = true;
    private boolean includeLogo = true;
    private boolean includeQr = true;

    /** path ไฟล์โลโก้ (PNG) — ว่าง = ไม่แสดง */
    private String logoPath;
    /** public URL ของหน้า "รายงานย้อนหลัง" สำหรับ QR — ว่าง = ไม่แสดง */
    private String reportUrl;

    private List<AuditGroupDto> topRequesters = new ArrayList<>();
    private List<AuditGroupDto> topAssignees = new ArrayList<>();

    /** จำนวน CR ต่อวัน (heatmap) */
    private List<HeatmapCell> heatmap = new ArrayList<>();

    /** จำนวน CR ต่อเดือนของช่วงก่อนหน้า (สำหรับกราฟแท่งคู่) */
    private List<MonthBucket> prevMonths = new ArrayList<>();

    @Getter
    @Setter
    public static class HeatmapCell {
        private LocalDate date;
        private long count;

        public HeatmapCell() {
        }

        public HeatmapCell(LocalDate date, long count) {
            this.date = date;
            this.count = count;
        }
    }

    @Getter
    @Setter
    public static class RiskSystem {
        private String name;
        private long total;
        private long failed;
        private int ratePct;

        public RiskSystem() {
        }

        public RiskSystem(String name, long total, long failed, int ratePct) {
            this.name = name;
            this.total = total;
            this.failed = failed;
            this.ratePct = ratePct;
        }
    }

    @Getter
    @Setter
    public static class BottleneckPhase {
        private String label;
        private double avgDays;

        public BottleneckPhase() {
        }

        public BottleneckPhase(String label, double avgDays) {
            this.label = label;
            this.avgDays = avgDays;
        }
    }

    @Getter
    @Setter
    public static class MonthBucket {
        private String label; // เช่น "3/2026"
        private long count;

        public MonthBucket() {
        }

        public MonthBucket(String label, long count) {
            this.label = label;
            this.count = count;
        }
    }
}
