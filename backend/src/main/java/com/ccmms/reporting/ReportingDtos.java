package com.ccmms.reporting;

import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import com.ccmms.attendance.AttendanceCalculator.AttendanceStats;
import com.ccmms.development.DevelopmentCategory;
import com.ccmms.mentoring.MeetingType;
import com.ccmms.mentoring.MentoringStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ReportingDtos {

    private ReportingDtos() {
    }

    public record SummaryMetric(String label, String value) {
    }

    public record TabularReportDto(
            ReportType reportType,
            String title,
            String scopeLabel,
            Instant generatedAt,
            List<String> policyNotes,
            List<SummaryMetric> metrics,
            List<String> columns,
            List<List<String>> rows) {
    }

    public record EnrollmentSummaryRow(
            String className,
            String academicYearName,
            Integer semesterNumber,
            String rollNumber,
            boolean active) {
    }

    public record MentoringSummaryRow(
            LocalDate sessionDate,
            MeetingType meetingType,
            MentoringStatus status,
            LocalDate followUpDate,
            String studentActionPlan) {
    }

    public record DevelopmentSummaryRow(
            DevelopmentCategory category,
            String title,
            String organization,
            String outcome,
            LocalDate startDate,
            LocalDate endDate,
            boolean published) {
    }

    /**
     * Scoped individual student summary omitting restricted personal/guardian contact,
     * address, DOB, and private mentoring internalNotes by default.
     */
    public record StudentSummaryReportDto(
            UUID studentId,
            String fullName,
            String admissionNumber,
            String activeClassName,
            String rollNumber,
            Instant generatedAt,
            List<EnrollmentSummaryRow> enrollments,
            AttendanceStats overallAttendance,
            StudentAcademicsResponse academics,
            List<MentoringSummaryRow> mentoringSessions,
            List<DevelopmentSummaryRow> developmentRecords) {
    }
}
