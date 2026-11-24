package com.wongsakronDBD.ChangeRequest.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;

class ThaiDateFormatterTest {

    @Test
    void date_usesBuddhistYearInDayMonthYearFormat() {
        assertThat(ThaiDateFormatter.date(LocalDate.of(2026, 11, 17))).isEqualTo("17/11/2569");
    }

    @Test
    void date_padsDayAndMonthToTwoDigits() {
        assertThat(ThaiDateFormatter.date(LocalDate.of(2025, 1, 5))).isEqualTo("05/01/2568");
    }

    @Test
    void dateTime_includesThaiTimeSuffix() {
        LocalDateTime dt = LocalDateTime.of(2026, 11, 17, 14, 30);
        assertThat(ThaiDateFormatter.dateTime(dt)).isEqualTo("17/11/2569 14:30 น.");
    }

    @Test
    void time_formatsToHoursMinutesWithSuffix() {
        assertThat(ThaiDateFormatter.time(LocalTime.of(9, 5))).isEqualTo("09:05 น.");
    }

    @Test
    void parts_splitForFormBoxes() {
        LocalDate d = LocalDate.of(2026, 3, 9);
        assertThat(ThaiDateFormatter.day(d)).isEqualTo("09");
        assertThat(ThaiDateFormatter.month(d)).isEqualTo("03");
        assertThat(ThaiDateFormatter.year(d)).isEqualTo("2569");
    }

    @Test
    void nulls_areRenderedAsEmptyStringNotLiteralNull() {
        assertThat(ThaiDateFormatter.date((LocalDate) null)).isEmpty();
        assertThat(ThaiDateFormatter.date((LocalDateTime) null)).isEmpty();
        assertThat(ThaiDateFormatter.dateTime(null)).isEmpty();
        assertThat(ThaiDateFormatter.time(null)).isEmpty();
        assertThat(ThaiDateFormatter.day((LocalDate) null)).isEmpty();
        assertThat(ThaiDateFormatter.year((LocalDate) null)).isEmpty();
    }

    @Test
    void yearBE_adds543() {
        assertThat(ThaiDateFormatter.yearBE(2026)).isEqualTo("2569");
    }
}
