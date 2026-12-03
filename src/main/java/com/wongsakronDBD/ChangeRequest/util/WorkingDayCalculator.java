package com.wongsakronDBD.ChangeRequest.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * คำนวณวันทำการ (จันทร์–ศุกร์) โดยหักวันหยุดที่ตั้งค่าไว้ (ค่าเริ่มต้นว่าง)
 * ห้าม hardcode วันหยุดราชการ — วันหยุดอ่านจาก config app.emergency.holidays (คั่นด้วย , รูปแบบ yyyy-MM-dd)
 */
@Service
public class WorkingDayCalculator {

    private final Set<LocalDate> holidays;

    public WorkingDayCalculator(@Value("${app.emergency.holidays:}") String holidaysCsv) {
        this.holidays = parseHolidays(holidaysCsv);
    }

    private static Set<LocalDate> parseHolidays(String csv) {
        if (csv == null || csv.isBlank()) {
            return new HashSet<>();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return LocalDate.parse(s);
                    } catch (Exception ex) {
                        return null;
                    }
                })
                .filter(d -> d != null)
                .collect(Collectors.toCollection(HashSet::new));
    }

    public boolean isBusinessDay(LocalDate date) {
        if (date == null) {
            return false;
        }
        DayOfWeek dow = date.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            return false;
        }
        return !holidays.contains(date);
    }

    /** บวกวันทำการ N วันจากวันที่เริ่ม (ไม่นับวันเริ่ม) — ข้าม เสาร์–อาทิตย์ และวันหยุดที่ตั้งค่า */
    public LocalDate plusBusinessDays(LocalDate start, int days) {
        LocalDate d = start;
        int remaining = Math.max(0, days);
        int guard = 0;
        while (remaining > 0 && guard++ < 10000) {
            d = d.plusDays(1);
            if (isBusinessDay(d)) {
                remaining--;
            }
        }
        return d;
    }

    public LocalDateTime plusBusinessDays(LocalDateTime start, int days) {
        if (start == null) {
            return null;
        }
        return plusBusinessDays(start.toLocalDate(), days).atStartOfDay();
    }

    /** จำนวนวันทำการระหว่างสองวัน (นับเฉพาะวันทำการหลังวันเริ่ม ถึงวันสิ้นสุดรวม) */
    public long businessDaysBetween(LocalDate fromInclusive, LocalDate toInclusive) {
        if (fromInclusive == null || toInclusive == null || toInclusive.isBefore(fromInclusive)) {
            return 0;
        }
        long count = 0;
        LocalDate d = fromInclusive;
        while (!d.isAfter(toInclusive)) {
            if (isBusinessDay(d)) {
                count++;
            }
            d = d.plusDays(1);
        }
        return count;
    }
}
