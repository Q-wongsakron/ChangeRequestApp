package com.wongsakronDBD.ChangeRequest.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * คำนวณจำนวน "วันทำการ" (ตัดเสาร์–อาทิตย์ออก ไม่ตัดวันหยุดราชการ) แบบนับรวมวันเริ่ม
 * ใช้ร่วมกันระหว่างการปิดคำร้อง manual และตัวปิดอัตโนมัติหลังเฝ้าระวัง
 */
public final class BusinessDays {

    private BusinessDays() {
    }

    public static long between(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) {
            return 0;
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("วันที่สิ้นสุดมากกว่าวันที่เริ่ม");
        }
        long businessDays = 0;
        LocalDate current = from.toLocalDate();
        LocalDate end = to.toLocalDate();
        while (!current.isAfter(end)) {
            DayOfWeek day = current.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                businessDays++;
            }
            current = current.plusDays(1);
        }
        return businessDays;
    }
}
