package com.ccmms.attendance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;

/**
 * Pure attendance calculation policy (D-06 and D-13):
 * - Official percentage = Present / (Present + Absent) * 100, rounded to 2 decimal places.
 * - Approved Leave (L), Holiday (H), and Not Marked (-) are excluded from the denominator.
 * - Leave totals are counted and displayed separately.
 * - Returns null percentage when Present + Absent == 0.
 */
public final class AttendanceCalculator {

    public static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("75.00");

    private AttendanceCalculator() {
    }

    public static AttendanceStats summarize(
            Collection<AttendanceStatus> statuses,
            int totalSlotsInPeriod,
            BigDecimal thresholdPercent) {
        int present = 0;
        int absent = 0;
        int approvedLeave = 0;
        int holiday = 0;
        if (statuses != null) {
            for (AttendanceStatus status : statuses) {
                if (status == null) {
                    continue;
                }
                switch (status) {
                    case P -> present++;
                    case A -> absent++;
                    case L -> approvedLeave++;
                    case H -> holiday++;
                }
            }
        }
        int marked = present + absent + approvedLeave + holiday;
        int notMarked = Math.max(0, totalSlotsInPeriod - marked);
        return fromCounts(present, absent, approvedLeave, holiday, notMarked, thresholdPercent);
    }

    public static AttendanceStats fromCounts(
            int present,
            int absent,
            int approvedLeave,
            int holiday,
            int notMarked,
            BigDecimal thresholdPercent) {
        BigDecimal threshold = thresholdPercent == null ? DEFAULT_THRESHOLD : thresholdPercent;
        int denominator = present + absent;
        BigDecimal percentage = null;
        boolean belowThreshold = false;
        if (denominator > 0) {
            percentage = BigDecimal.valueOf(present)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
            belowThreshold = percentage.compareTo(threshold) < 0;
        }
        return new AttendanceStats(
                present,
                absent,
                approvedLeave,
                holiday,
                notMarked,
                denominator,
                percentage,
                threshold,
                belowThreshold);
    }

    public record AttendanceStats(
            int presentCount,
            int absentCount,
            int approvedLeaveCount,
            int holidayCount,
            int notMarkedCount,
            int workingDaysMarked,
            BigDecimal officialPercentage,
            BigDecimal thresholdPercent,
            boolean belowThreshold) {
    }
}
