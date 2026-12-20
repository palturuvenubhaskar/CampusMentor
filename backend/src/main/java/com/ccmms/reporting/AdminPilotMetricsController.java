package com.ccmms.reporting;

import com.ccmms.common.security.SecurityMetricsService;
import com.ccmms.identity.AccessScopeService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes live PRD section 9 operational & pilot readiness metrics computed strictly
 * from PostgreSQL records and runtime security counters (no fabricated metrics).
 */
@RestController
@RequestMapping("/api/admin/pilot-metrics")
public class AdminPilotMetricsController {

    private final AccessScopeService accessScopeService;
    private final JdbcTemplate jdbcTemplate;
    private final SecurityMetricsService securityMetricsService;

    public AdminPilotMetricsController(
            AccessScopeService accessScopeService,
            JdbcTemplate jdbcTemplate,
            SecurityMetricsService securityMetricsService) {
        this.accessScopeService = accessScopeService;
        this.jdbcTemplate = jdbcTemplate;
        this.securityMetricsService = securityMetricsService;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public PilotMetricsDto pilotMetrics() {
        accessScopeService.requireAdmin();

        long activeStudents = queryLong("SELECT COUNT(*) FROM student WHERE active = TRUE");
        long profilesWithCoreData = queryLong("""
                SELECT COUNT(*) FROM student s
                WHERE s.active = TRUE
                  AND s.date_of_birth IS NOT NULL
                  AND COALESCE(TRIM(s.phone), '') <> ''
                  AND COALESCE(TRIM(s.email), '') <> ''
                  AND EXISTS (SELECT 1 FROM guardian g WHERE g.student_id = s.id)
                """);
        BigDecimal profileCompletenessPercent = ratioPercent(profilesWithCoreData, activeStudents);

        long totalAttendanceEntries = queryLong("SELECT COUNT(*) FROM attendance_record");
        long attendanceCorrections = queryLong(
                "SELECT COUNT(*) FROM attendance_audit WHERE previous_status IS NOT NULL");
        long cleanAttendance = Math.max(0L, totalAttendanceEntries - attendanceCorrections);
        BigDecimal firstPassAttendancePercent = totalAttendanceEntries == 0
                ? null
                : ratioPercent(cleanAttendance, totalAttendanceEntries);

        long pendingLeaveRequests = queryLong(
                "SELECT COUNT(*) FROM leave_request WHERE status = 'PENDING'");
        long decidedLeaveRequests = queryLong(
                "SELECT COUNT(*) FROM leave_request WHERE status IN ('APPROVED', 'REJECTED') AND reviewed_at IS NOT NULL");
        Double avgTurnaroundHoursRaw = jdbcTemplate.queryForObject("""
                SELECT AVG(EXTRACT(EPOCH FROM (reviewed_at - created_at)) / 3600.0)
                FROM leave_request
                WHERE status IN ('APPROVED', 'REJECTED') AND reviewed_at IS NOT NULL
                """, Double.class);
        BigDecimal averageLeaveTurnaroundHours = avgTurnaroundHoursRaw == null
                ? null
                : BigDecimal.valueOf(avgTurnaroundHoursRaw).setScale(2, RoundingMode.HALF_UP);

        long totalMentoringSessions = queryLong("SELECT COUNT(*) FROM mentoring_session");
        long completedMentoringSessions = queryLong(
                "SELECT COUNT(*) FROM mentoring_session WHERE status = 'COMPLETED'");
        long auditLogCount = queryLong("SELECT COUNT(*) FROM audit_log");

        return new PilotMetricsDto(
                activeStudents,
                profilesWithCoreData,
                profileCompletenessPercent,
                totalAttendanceEntries,
                attendanceCorrections,
                firstPassAttendancePercent,
                pendingLeaveRequests,
                decidedLeaveRequests,
                averageLeaveTurnaroundHours,
                totalMentoringSessions,
                completedMentoringSessions,
                auditLogCount,
                securityMetricsService.getForbiddenAccessCount(),
                securityMetricsService.getRateLimitedLoginCount(),
                Instant.now());
    }

    private long queryLong(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }

    private static BigDecimal ratioPercent(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    public record PilotMetricsDto(
            long activeStudents,
            long profilesWithCoreData,
            BigDecimal profileCompletenessPercent,
            long totalAttendanceEntries,
            long attendanceCorrections,
            BigDecimal firstPassAttendancePercent,
            long pendingLeaveRequests,
            long decidedLeaveRequests,
            BigDecimal averageLeaveTurnaroundHours,
            long totalMentoringSessions,
            long completedMentoringSessions,
            long auditLogCount,
            long forbiddenAccessCount,
            long rateLimitedLoginCount,
            Instant measuredAt) {
    }
}
