package com.ccmms.academics;

import com.ccmms.institution.InstitutionDtos.SubjectDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AcademicsDtos {

    private AcademicsDtos() {
    }

    public record GradeBandDto(
            UUID id,
            String letterGrade,
            BigDecimal gradePoint,
            BigDecimal minPercentage,
            BigDecimal maxPercentage,
            boolean passing,
            int sortOrder) {
    }

    public record GradingPolicyDto(
            UUID id,
            BigDecimal passMinimumPercentage,
            boolean creditWeighted,
            int roundingScale,
            PolicyRoundingMode roundingMode,
            Instant updatedAt,
            List<GradeBandDto> bands) {
    }

    public record GradeBandInput(
            @NotBlank @Size(max = 10) String letterGrade,
            @NotNull @DecimalMin("0.00") @DecimalMax("20.00") BigDecimal gradePoint,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal minPercentage,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal maxPercentage,
            boolean passing) {
    }

    public record UpdateGradingPolicyRequest(
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal passMinimumPercentage,
            boolean creditWeighted,
            @Min(0) @Max(4) int roundingScale,
            @NotNull PolicyRoundingMode roundingMode,
            @NotEmpty List<@Valid GradeBandInput> bands) {
    }

    public record ExamDto(
            UUID id,
            UUID subjectOfferingId,
            String name,
            ExamType examType,
            BigDecimal maxMarks,
            BigDecimal weightagePercent,
            LocalDate examDate,
            ExamVerificationStatus verificationStatus,
            Instant submittedAt,
            String verifiedByUsername,
            Instant verifiedAt,
            String verificationRemarks,
            int markedCount,
            int studentCount) {
    }

    public record SubjectOfferingDto(
            UUID id,
            UUID classSectionId,
            UUID subjectId,
            String subjectCode,
            String subjectName,
            BigDecimal credits,
            List<ExamDto> exams) {
    }

    public record CreateSubjectOfferingRequest(
            @NotNull UUID subjectId,
            @DecimalMin("0.0") @DecimalMax("30.0") BigDecimal credits) {
    }

    public record CreateExamRequest(
            @NotBlank @Size(max = 120) String name,
            @NotNull ExamType examType,
            @NotNull @DecimalMin("1.00") @DecimalMax("1000.00") BigDecimal maxMarks,
            @NotNull @DecimalMin("1.00") @DecimalMax("100.00") BigDecimal weightagePercent,
            LocalDate examDate) {
    }

    public record ExamMarkRowDto(
            UUID studentId,
            String admissionNumber,
            String rollNumber,
            String fullName,
            BigDecimal marksObtained,
            boolean absent,
            String remarks,
            Instant updatedAt) {
    }

    public record ExamMarksSheetResponse(
            ExamDto exam,
            SubjectOfferingDto subjectOffering,
            String classSectionName,
            boolean canEdit,
            List<ExamMarkRowDto> rows) {
    }

    public record MarkEntryInput(
            @NotNull UUID studentId,
            @DecimalMin("0.00") BigDecimal marksObtained,
            boolean absent,
            @Size(max = 300) String remarks) {
    }

    public record SaveExamMarksRequest(
            @NotEmpty List<@Valid MarkEntryInput> entries,
            @Size(max = 500) String reason) {
    }

    public record MarkAuditDto(
            UUID id,
            UUID studentId,
            String rollNumber,
            String studentName,
            BigDecimal previousMarks,
            Boolean previousAbsent,
            BigDecimal newMarks,
            boolean newAbsent,
            String actorUsername,
            String reason,
            Instant changedAt) {
    }

    public record ExamActionRequest(@Size(max = 1000) String remarks) {
    }

    public record RequiredRemarksRequest(@NotBlank @Size(max = 1000) String remarks) {
    }

    public record StudentExamScoreDto(
            UUID examId,
            String examName,
            ExamType examType,
            BigDecimal maxMarks,
            BigDecimal weightagePercent,
            ExamVerificationStatus verificationStatus,
            BigDecimal marksObtained,
            boolean absent,
            String remarks) {
    }

    public record StudentSubjectSummaryDto(
            UUID subjectOfferingId,
            String subjectCode,
            String subjectName,
            BigDecimal credits,
            BigDecimal percentage,
            String letterGrade,
            BigDecimal gradePoint,
            boolean passed,
            boolean evaluated,
            List<StudentExamScoreDto> exams) {
    }

    public record StudentSemesterAcademicsDto(
            UUID classSectionId,
            String classSectionName,
            String academicYearName,
            Integer semesterNumber,
            boolean activeEnrollment,
            BigDecimal sgpa,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int backlogCount,
            List<StudentSubjectSummaryDto> subjects) {
    }

    public record BacklogDto(
            UUID id,
            UUID classSectionId,
            String classSectionName,
            UUID subjectOfferingId,
            String subjectCode,
            String subjectName,
            BacklogStatus status,
            String remarks,
            Instant recordedAt,
            Instant clearedAt) {
    }

    public record StudentAcademicsResponse(
            UUID studentId,
            String studentName,
            String admissionNumber,
            BigDecimal cgpa,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int openBacklogCount,
            boolean creditWeightedPolicy,
            List<StudentSemesterAcademicsDto> semesters,
            List<BacklogDto> backlogs) {
    }

    public record MentorAcademicsOverviewResponse(
            UUID classSectionId,
            String classSectionName,
            List<SubjectDto> availableSubjects,
            List<SubjectOfferingDto> offerings) {
    }

    public record HodClassAcademicsSummaryDto(
            UUID classSectionId,
            String classSectionName,
            int semesterNumber,
            String mentorName,
            int offeringCount,
            int draftExamCount,
            int submittedExamCount,
            int verifiedExamCount,
            int returnedExamCount,
            int openBacklogCount) {
    }

    public record HodExamQueueItemDto(
            UUID examId,
            UUID classSectionId,
            String classSectionName,
            String subjectCode,
            String subjectName,
            String examName,
            ExamType examType,
            BigDecimal maxMarks,
            ExamVerificationStatus verificationStatus,
            Instant submittedAt,
            String verifiedByUsername,
            Instant verifiedAt,
            String verificationRemarks) {
    }

    public record HodAcademicsOverviewResponse(
            String departmentName,
            List<HodClassAcademicsSummaryDto> classes,
            List<HodExamQueueItemDto> exams) {
    }

    public enum MarksImportRowStatus {
        VALID,
        DUPLICATE,
        ERROR
    }

    public record MarksImportRowDto(
            int rowNumber,
            String rollNumber,
            String admissionNumber,
            String studentName,
            BigDecimal marksObtained,
            boolean absent,
            String remarks,
            MarksImportRowStatus status,
            List<String> errors) {
    }

    public record MarksImportPreviewDto(
            UUID previewId,
            UUID examId,
            String examName,
            BigDecimal maxMarks,
            int totalRows,
            int validCount,
            int duplicateCount,
            int errorCount,
            boolean canCommit,
            List<String> headerErrors,
            List<MarksImportRowDto> rows,
            Instant expiresAt) {
    }

    public record MarksImportCommitResultDto(
            UUID examId,
            String examName,
            int savedCount) {
    }
}
