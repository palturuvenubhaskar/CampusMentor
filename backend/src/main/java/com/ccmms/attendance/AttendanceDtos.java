package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceCalculator.AttendanceStats;
import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AttendanceDtos {

    private AttendanceDtos() {
    }

    public record SemesterPolicyOverrideDto(
            UUID semesterId,
            String academicYearName,
            int semesterNumber,
            BigDecimal minAttendancePercent,
            Instant updatedAt) {
    }

    public record AttendancePolicyResponse(
            BigDecimal institutionMinPercent,
            Instant institutionUpdatedAt,
            List<SemesterPolicyOverrideDto> semesterOverrides) {
    }

    public record UpdateInstitutionPolicyRequest(
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal minAttendancePercent) {
    }

    public record UpdateSemesterPolicyRequest(
            @NotNull UUID semesterId,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal minAttendancePercent) {
    }

    public record MonthlyRegisterRowDto(
            UUID studentId,
            String admissionNumber,
            String rollNumber,
            String fullName,
            boolean active,
            Map<Integer, AttendanceStatus> statuses,
            AttendanceStats stats) {
    }

    public record MonthlyRegisterResponse(
            ClassSectionDto classSection,
            int year,
            int month,
            int daysInMonth,
            BigDecimal thresholdPercent,
            boolean canEdit,
            List<MonthlyRegisterRowDto> students) {
    }

    public record AttendanceCellUpdate(
            @NotNull UUID studentId,
            @NotNull LocalDate date,
            AttendanceStatus status,
            @Size(max = 500) String reason) {
    }

    public record SaveAttendanceRequest(
            @NotEmpty List<@Valid AttendanceCellUpdate> entries,
            @Size(max = 500) String defaultReason) {
    }

    public enum BulkDayActionType {
        MARK_UNMARKED_PRESENT,
        MARK_ALL_PRESENT,
        MARK_DAY_HOLIDAY,
        CLEAR_DAY
    }

    public record BulkAttendanceRequest(
            @NotNull LocalDate date,
            @NotNull BulkDayActionType action,
            @Size(max = 500) String reason) {
    }

    public record AttendanceAuditDto(
            UUID id,
            UUID studentId,
            String rollNumber,
            String studentName,
            LocalDate attendanceDate,
            String actorUsername,
            AttendanceStatus previousStatus,
            AttendanceStatus newStatus,
            String reason,
            Instant changedAt) {
    }

    public record DailyAttendanceEntryDto(
            LocalDate date,
            AttendanceStatus status) {
    }

    public record MonthlyAttendanceBreakdownDto(
            int year,
            int month,
            int presentCount,
            int absentCount,
            int approvedLeaveCount,
            int holidayCount,
            BigDecimal officialPercentage,
            boolean belowThreshold) {
    }

    public record StudentEnrollmentOptionDto(
            UUID classSectionId,
            String classSectionName,
            String academicYearName,
            Integer semesterNumber,
            String rollNumber,
            boolean active) {
    }

    public record StudentAttendanceResponse(
            UUID studentId,
            String studentName,
            String admissionNumber,
            UUID classSectionId,
            String classSectionName,
            String academicYearName,
            Integer semesterNumber,
            String rollNumber,
            BigDecimal thresholdPercent,
            int year,
            int month,
            int daysInMonth,
            AttendanceStats overallStats,
            AttendanceStats monthlyStats,
            List<DailyAttendanceEntryDto> dailyRecords,
            List<MonthlyAttendanceBreakdownDto> monthlyBreakdown,
            List<StudentEnrollmentOptionDto> availableEnrollments) {
    }

    public record LowAttendanceStudentDto(
            UUID studentId,
            String admissionNumber,
            String rollNumber,
            String fullName,
            int presentCount,
            int absentCount,
            int approvedLeaveCount,
            BigDecimal officialPercentage) {
    }

    public record MentorDashboardResponse(
            ClassSectionDto classSection,
            int studentCount,
            LocalDate todayDate,
            int todayMarkedCount,
            int todayPresentCount,
            int todayAbsentCount,
            int todayLeaveCount,
            int todayHolidayCount,
            int todayNotMarkedCount,
            BigDecimal averageAttendancePercent,
            BigDecimal thresholdPercent,
            int pendingLeaveCount,
            int upcomingFollowUpCount,
            List<LowAttendanceStudentDto> lowAttendanceStudents) {
    }
}
