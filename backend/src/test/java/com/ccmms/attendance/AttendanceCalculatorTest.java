package com.ccmms.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import com.ccmms.attendance.AttendanceCalculator.AttendanceStats;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;

class AttendanceCalculatorTest {

    @Test
    void officialPercentageExcludesLeaveHolidayAndNotMarked() {
        // 3 Present, 1 Absent, 2 Approved Leave, 1 Holiday, 3 Not Marked (out of 10 days)
        // Official % = 3 / (3 + 1) = 75.00%
        AttendanceStats stats = AttendanceCalculator.summarize(
                List.of(
                        AttendanceStatus.P, AttendanceStatus.P, AttendanceStatus.P,
                        AttendanceStatus.A,
                        AttendanceStatus.L, AttendanceStatus.L,
                        AttendanceStatus.H),
                10,
                new BigDecimal("75.00"));

        assertThat(stats.presentCount()).isEqualTo(3);
        assertThat(stats.absentCount()).isEqualTo(1);
        assertThat(stats.approvedLeaveCount()).isEqualTo(2);
        assertThat(stats.holidayCount()).isEqualTo(1);
        assertThat(stats.notMarkedCount()).isEqualTo(3);
        assertThat(stats.workingDaysMarked()).isEqualTo(4);
        assertThat(stats.officialPercentage()).isEqualByComparingTo("75.00");
        assertThat(stats.belowThreshold()).isFalse();
    }

    @Test
    void notMarkedAndHolidayNeverCountAsAbsentAndZeroDenominatorReturnsNull() {
        AttendanceStats stats = AttendanceCalculator.summarize(
                List.of(AttendanceStatus.L, AttendanceStatus.H),
                28,
                new BigDecimal("75.00"));

        assertThat(stats.absentCount()).isZero();
        assertThat(stats.notMarkedCount()).isEqualTo(26);
        assertThat(stats.workingDaysMarked()).isZero();
        assertThat(stats.officialPercentage()).isNull();
        assertThat(stats.belowThreshold()).isFalse();
    }

    @Test
    void thresholdIsConfigurable() {
        List<AttendanceStatus> statuses = List.of(
                AttendanceStatus.P, AttendanceStatus.P, AttendanceStatus.P, AttendanceStatus.A);

        AttendanceStats under75 = AttendanceCalculator.summarize(statuses, 4, new BigDecimal("75.00"));
        AttendanceStats under80 = AttendanceCalculator.summarize(statuses, 4, new BigDecimal("80.00"));

        assertThat(under75.officialPercentage()).isEqualByComparingTo("75.00");
        assertThat(under75.belowThreshold()).isFalse();
        assertThat(under80.belowThreshold()).isTrue();
    }

    @Test
    void leapYearAndStandardMonthDayCountsMatchCalendar() {
        assertThat(YearMonth.of(2024, 2).lengthOfMonth()).isEqualTo(29);
        assertThat(YearMonth.of(2025, 2).lengthOfMonth()).isEqualTo(28);
        assertThat(YearMonth.of(2026, 4).lengthOfMonth()).isEqualTo(30);
        assertThat(YearMonth.of(2026, 12).lengthOfMonth()).isEqualTo(31);
    }
}
