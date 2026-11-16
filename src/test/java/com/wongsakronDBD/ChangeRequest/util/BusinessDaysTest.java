package com.wongsakronDBD.ChangeRequest.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BusinessDaysTest {

    @Test
    void countsWeekdaysInclusive() {
        // Mon 5 Jan 2026 .. Wed 7 Jan 2026 = 3 วันทำการ
        long days = BusinessDays.between(
                LocalDateTime.of(2026, 1, 5, 9, 0),
                LocalDateTime.of(2026, 1, 7, 18, 0));
        assertThat(days).isEqualTo(3);
    }

    @Test
    void skipsWeekend() {
        // Fri 9 Jan 2026 .. Mon 12 Jan 2026 = ศุกร์ + จันทร์ = 2
        long days = BusinessDays.between(
                LocalDateTime.of(2026, 1, 9, 9, 0),
                LocalDateTime.of(2026, 1, 12, 9, 0));
        assertThat(days).isEqualTo(2);
    }

    @Test
    void weekendOnly_isZero() {
        // Sat 10 Jan 2026 .. Sat = 0
        long days = BusinessDays.between(
                LocalDateTime.of(2026, 1, 10, 9, 0),
                LocalDateTime.of(2026, 1, 10, 23, 0));
        assertThat(days).isZero();
    }

    @Test
    void throwsWhenEndBeforeStart() {
        assertThatThrownBy(() -> BusinessDays.between(
                LocalDateTime.of(2026, 1, 7, 0, 0),
                LocalDateTime.of(2026, 1, 5, 0, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
