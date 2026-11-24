package com.wongsakronDBD.ChangeRequest.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * ตัวแปลงวันที่/เวลาเป็นรูปแบบไทย (พ.ศ.) ที่ใช้ร่วมกันทั้งระบบ
 * กติกา: วันที่ = วัน/เดือน/ปี พ.ศ. (เช่น 17/11/2569), เวลา = HH:mm น.
 * ค่า null จะคืนสตริงว่าง (ไม่พิมพ์คำว่า "null")
 *
 * หมายเหตุ: จงใจไม่ใช้ java.time.chrono.ThaiBuddhistDate เพื่อให้ควบคุมรูปแบบสตริงได้ตรงตามฟอร์ม
 */
public final class ThaiDateFormatter {

    public static final int BUDDHIST_OFFSET = 543;

    private ThaiDateFormatter() {
    }

    /** 17/11/2569 */
    public static String date(LocalDate date) {
        if (date == null) return "";
        return two(date.getDayOfMonth()) + "/" + two(date.getMonthValue()) + "/" + yearBE(date.getYear());
    }

    public static String date(LocalDateTime dateTime) {
        return dateTime == null ? "" : date(dateTime.toLocalDate());
    }

    /** 17/11/2569 14:30 น. */
    public static String dateTime(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        return date(dateTime.toLocalDate()) + " " + time(dateTime.toLocalTime());
    }

    /** 14:30 น. */
    public static String time(LocalTime time) {
        if (time == null) return "";
        return two(time.getHour()) + ":" + two(time.getMinute()) + " น.";
    }

    /** HH:mm (ไม่มี "น.") สำหรับช่องที่แยกเวลาไว้แล้ว */
    public static String clock(LocalTime time) {
        if (time == null) return "";
        return two(time.getHour()) + ":" + two(time.getMinute());
    }

    public static String day(LocalDate date)      { return date == null ? "" : two(date.getDayOfMonth()); }
    public static String month(LocalDate date)    { return date == null ? "" : two(date.getMonthValue()); }
    public static String year(LocalDate date)     { return date == null ? "" : yearBE(date.getYear()); }

    public static String day(LocalDateTime dt)    { return dt == null ? "" : day(dt.toLocalDate()); }
    public static String month(LocalDateTime dt)  { return dt == null ? "" : month(dt.toLocalDate()); }
    public static String year(LocalDateTime dt)   { return dt == null ? "" : year(dt.toLocalDate()); }

    /** 2569 จาก ค.ศ. 2026 */
    public static String yearBE(int christianYear) {
        return String.valueOf(christianYear + BUDDHIST_OFFSET);
    }

    private static String two(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }
}
