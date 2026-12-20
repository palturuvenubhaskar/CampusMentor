package com.ccmms.students;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class StudentDtos {

    private StudentDtos() {
    }

    public record StudentSummaryDto(
            UUID id,
            UUID userId,
            String username,
            String admissionNumber,
            String fullName,
            boolean active,
            boolean mustChangePassword,
            UUID classSectionId,
            String classSectionName,
            UUID departmentId,
            String departmentCode,
            String departmentName,
            String branchCode,
            Integer semesterNumber,
            String rollNumber,
            Instant createdAt) {
    }

    public record GuardianDto(
            UUID id,
            String name,
            String relationship,
            String phone,
            String email,
            boolean primary) {
    }

    public record EnrollmentHistoryDto(
            UUID id,
            UUID classSectionId,
            String classSectionName,
            String departmentCode,
            String departmentName,
            String branchCode,
            String branchName,
            String academicYearName,
            Integer semesterNumber,
            String batchName,
            Integer yearOfStudy,
            String sectionName,
            String rollNumber,
            Instant startedAt,
            Instant endedAt,
            String endReason) {
    }

    public record StudentDocumentDto(
            UUID id,
            String category,
            String originalFilename,
            String contentType,
            long sizeBytes,
            Instant uploadedAt,
            String accessClassification) {
    }

    public record StudentProfileDto(
            UUID id,
            UUID userId,
            String username,
            String admissionNumber,
            String fullName,
            boolean active,
            boolean mustChangePassword,
            LocalDate dateOfBirth,
            String gender,
            String phone,
            String email,
            String address,
            EnrollmentHistoryDto currentEnrollment,
            List<EnrollmentHistoryDto> enrollments,
            List<GuardianDto> guardians,
            List<StudentDocumentDto> documents,
            boolean canEdit,
            Instant createdAt) {
    }

    public record StudentSelfProfileDto(
            UUID id,
            String username,
            String admissionNumber,
            String fullName,
            boolean active,
            LocalDate dateOfBirth,
            String gender,
            String phone,
            String email,
            String address,
            EnrollmentHistoryDto currentEnrollment,
            List<EnrollmentHistoryDto> enrollments,
            List<GuardianDto> guardians,
            boolean readOnly,
            Instant createdAt) {
    }

    public record CreateStudentRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,60}$",
                    message = "Username must be 3-60 characters using letters, digits, dot, underscore, or hyphen")
            String username,
            @NotBlank @Size(max = 40) String admissionNumber,
            @NotBlank @Size(max = 150) String fullName,
            @NotNull UUID classSectionId,
            @NotBlank @Size(max = 40) String rollNumber,
            @PastOrPresent LocalDate dateOfBirth,
            @Size(max = 30) String gender,
            @Size(max = 30) String phone,
            @Email @Size(max = 200) String email,
            @Size(max = 500) String address,
            Boolean active,
            @Size(max = 150) String guardianName,
            @Size(max = 50) String guardianRelationship,
            @Size(max = 30) String guardianPhone,
            @Email @Size(max = 200) String guardianEmail) {
    }

    public record UpdateStudentRequest(
            @NotBlank @Size(max = 150) String fullName,
            @PastOrPresent LocalDate dateOfBirth,
            @Size(max = 30) String gender,
            @Size(max = 30) String phone,
            @Email @Size(max = 200) String email,
            @Size(max = 500) String address,
            @Size(max = 150) String guardianName,
            @Size(max = 50) String guardianRelationship,
            @Size(max = 30) String guardianPhone,
            @Email @Size(max = 200) String guardianEmail) {
    }

    public record TransitionEnrollmentRequest(
            @NotNull UUID classSectionId,
            @NotBlank @Size(max = 40) String rollNumber,
            @NotBlank @Size(max = 300) String reason) {
    }

    public record CreatedStudentResponse(
            StudentProfileDto student,
            String temporaryPassword) {
    }

    public enum StudentImportRowStatus {
        VALID,
        DUPLICATE,
        ERROR
    }

    public record StudentImportRowDto(
            int rowNumber,
            String admissionNumber,
            String rollNumber,
            String fullName,
            String username,
            String email,
            String phone,
            String dateOfBirth,
            String gender,
            String guardianName,
            StudentImportRowStatus status,
            List<String> errors) {
    }

    public record StudentImportPreviewDto(
            UUID previewId,
            UUID classSectionId,
            String classSectionName,
            int totalRows,
            int validCount,
            int duplicateCount,
            int errorCount,
            boolean canCommit,
            List<String> headerErrors,
            List<StudentImportRowDto> rows,
            Instant expiresAt) {
    }

    public record ImportedStudentCredentialDto(
            UUID studentId,
            String admissionNumber,
            String rollNumber,
            String fullName,
            String username,
            String temporaryPassword) {
    }

    public record StudentImportCommitResultDto(
            UUID classSectionId,
            String classSectionName,
            int createdCount,
            int skippedCount,
            int failedCount,
            List<ImportedStudentCredentialDto> createdStudents) {
    }
}
