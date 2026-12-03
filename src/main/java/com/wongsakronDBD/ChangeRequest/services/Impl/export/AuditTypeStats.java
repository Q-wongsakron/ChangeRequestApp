package com.wongsakronDBD.ChangeRequest.services.Impl.export;

import com.wongsakronDBD.ChangeRequest.domain.dtos.AuditExportRow;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.ChangeStatus;
import com.wongsakronDBD.ChangeRequest.domain.entities.enums.UrgencyLevel;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * สถิติแยกตาม "ประเภทการเปลี่ยนแปลง" (Major / Minor / Standard / Emergency) สำหรับรายงาน Audit
 * - คำนวณจาก AuditExportRow โดยตรง (ไม่ต้องแก้ AuditReportModel)
 * - ใช้ชื่อ enum เป็น key (name()) จึงไม่ผูกกับค่าคงที่ของ ChangeType
 * - แสดงครบ 4 ประเภทหลักเสมอ (แม้ไม่มีข้อมูล) เพื่อให้เปรียบเทียบได้คงที่
 *
 * นิยาม
 *  - ปิดสำเร็จ     = CLOSED_SUCCESS
 *  - ยุติ/ยกเลิก   = CLOSED_FAILED, REJECTED, CANCELLED
 *  - ร่าง          = DRAFT (หรือไม่มีสถานะ)
 *  - กำลังดำเนินการ = สถานะอื่นทั้งหมด
 *  - อัตราปิดสำเร็จ = ปิดสำเร็จ / (ปิดสำเร็จ + ยุติ/ยกเลิก)  (-1 ถ้ายังไม่มี CR ที่จบ)
 *  - เฉลี่ยปิด(วัน) = เฉลี่ยจาก createdAt ถึง closedAt ของรายการที่ปิดแล้ว (-1 ถ้าไม่มี)
 */
public final class AuditTypeStats {

    private AuditTypeStats() {
    }

    public record TypeStat(String key, String label, String description, int rgb,
                           long total, long closedSuccess, long inProgress, long failed, long draft,
                           long urgent, long closedCount, double avgClosureDays,
                           int successRatePct, int sharePct) {
    }

    private static final List<String> ORDER = List.of("MAJOR", "MINOR", "STANDARD", "EMERGENCY");

    private static final class Acc {
        long total;
        long ok;
        long prog;
        long fail;
        long draft;
        long urgent;
        long closed;
        long daysSum;
    }

    public static String keyOf(AuditExportRow r) {
        return r == null || r.getChangeType() == null ? "UNKNOWN" : r.getChangeType().name();
    }

    public static String label(String key) {
        return switch (key) {
            case "MAJOR" -> "Major";
            case "MINOR" -> "Minor";
            case "STANDARD" -> "Standard";
            case "EMERGENCY" -> "Emergency";
            case "UNKNOWN" -> "ไม่ระบุ";
            default -> key;
        };
    }

    public static String description(String key) {
        return switch (key) {
            case "MAJOR" -> "การเปลี่ยนแปลงสำคัญ (ผ่านการพิจารณาของ CAB)";
            case "MINOR" -> "การเปลี่ยนแปลงเล็กน้อย (Service Owner อนุมัติ)";
            case "STANDARD" -> "การเปลี่ยนแปลงมาตรฐาน";
            case "EMERGENCY" -> "การเปลี่ยนแปลงฉุกเฉิน (เสร็จภายใน 12 ชั่วโมง)";
            default -> "ประเภทอื่น ๆ";
        };
    }

    /** สีประจำประเภท (RGB) ใช้ร่วมกันทั้ง Excel และ PDF */
    public static int rgb(String key) {
        return switch (key) {
            case "MAJOR" -> 0x7C3AED;
            case "MINOR" -> 0x2563EB;
            case "STANDARD" -> 0x14B8A6;
            case "EMERGENCY" -> 0xE11D48;
            default -> 0x94A3B8;
        };
    }

    public static List<TypeStat> compute(List<AuditExportRow> rows) {
        Map<String, Acc> map = new LinkedHashMap<>();
        for (String k : ORDER) {
            map.put(k, new Acc());
        }
        if (rows != null) {
            for (AuditExportRow r : rows) {
                Acc a = map.computeIfAbsent(keyOf(r), k -> new Acc());
                a.total++;
                ChangeStatus s = r.getStatus();
                if (s == ChangeStatus.CLOSED_SUCCESS) {
                    a.ok++;
                } else if (s == ChangeStatus.CLOSED_FAILED || s == ChangeStatus.REJECTED || s == ChangeStatus.CANCELLED) {
                    a.fail++;
                } else if (s == null || s == ChangeStatus.DRAFT) {
                    a.draft++;
                } else {
                    a.prog++;
                }
                if (r.getUrgency() == UrgencyLevel.URGENT) {
                    a.urgent++;
                }
                if (r.getCreatedAt() != null && r.getClosedAt() != null) {
                    a.closed++;
                    a.daysSum += Math.max(0, ChronoUnit.DAYS.between(
                            r.getCreatedAt().toLocalDate(), r.getClosedAt().toLocalDate()));
                }
            }
        }
        long all = 0;
        for (Acc a : map.values()) {
            all += a.total;
        }
        List<TypeStat> out = new ArrayList<>();
        for (Map.Entry<String, Acc> e : map.entrySet()) {
            Acc a = e.getValue();
            String k = e.getKey();
            long finished = a.ok + a.fail;
            int rate = finished == 0 ? -1 : (int) Math.round(a.ok * 100.0 / finished);
            double avg = a.closed == 0 ? -1 : (double) a.daysSum / a.closed;
            int share = all == 0 ? 0 : (int) Math.round(a.total * 100.0 / all);
            out.add(new TypeStat(k, label(k), description(k), rgb(k),
                    a.total, a.ok, a.prog, a.fail, a.draft, a.urgent, a.closed, avg, rate, share));
        }
        return out;
    }
}