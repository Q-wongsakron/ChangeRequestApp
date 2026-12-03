package com.wongsakronDBD.ChangeRequest.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class WorkingDayCalculatorTest {

    private final WorkingDayCalculator calc = new WorkingDayCalculator("2026-01-01,2026-04-13");

    @Test
    void skipsWeekends() {
        // ศุกร์ 2026-01-02 + 1 วันทำการ → จันทร์ 2026-01-05
        assertThat(calc.plusBusinessDays(LocalDate.of(2026, 1, 2), 1)).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(calc.isBusinessDay(LocalDate.of(2026, 1, 3))).isFalse(); // เสาร์
        assertThat(calc.isBusinessDay(LocalDate.of(2026, 1, 4))).isFalse(); // อาทิตย์
    }

    @Test
    void skipsConfiguredHoliday() {
        // พฤหัสบดี 2026-01-01 เป็นวันหยุด → +1 วันทำการ = ศุกร์ 2026-01-02
        assertThat(calc.plusBusinessDays(LocalDate.of(2025, 12, 31), 1)).isEqualTo(LocalDate.of(2026, 1, 2));
        // หยุด 2026-04-13 (จันทร์) → 2026-04-10 (ศุกร์) +1 = 2026-04-14 (อังคาร)
        assertThat(calc.plusBusinessDays(LocalDate.of(2026, 4, 10), 1)).isEqualTo(LocalDate.of(2026, 4, 14));
    }

    @Test
    void threeBusinessDays() {
        // อังคาร 2026-01-06 + 3 วันทำการ = ศุกร์ 2026-01-09
        assertThat(calc.plusBusinessDays(LocalDate.of(2026, 1, 6), 3)).isEqualTo(LocalDate.of(2026, 1, 9));
        // พุธ 2026-01-07 + 3 = จันทร์ 2026-01-12
        assertThat(calc.plusBusinessDays(LocalDate.of(2026, 1, 7), 3)).isEqualTo(LocalDate.of(2026, 1, 12));
    }

    @Test
    void emptyHolidayConfigAllowsAllWeekdays() {
        WorkingDayCalculator noHoliday = new WorkingDayCalculator("");
        assertThat(noHoliday.plusBusinessDays(LocalDate.of(2026, 1, 1), 1)).isEqualTo(LocalDate.of(2026, 1, 2));
    }

    @Test
    void businessDaysBetween() {
        // จันทร์ 2026-01-05 ถึง ศุกร์ 2026-01-09 = 5 วันทำการ
        assertThat(calc.businessDaysBetween(LocalDate.of(2026, 1, 5), LocalDate.of(2026, 1, 9))).isEqualTo(5);
    }
}
