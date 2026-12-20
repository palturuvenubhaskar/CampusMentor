package com.ccmms.classmanagement;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ClassManagementDtos {

    private ClassManagementDtos() {
    }

    public record SectionDto(
            UUID id,
            UUID branchId,
            String branchCode,
            String branchName,
            UUID departmentId,
            String departmentCode,
            String departmentName,
            int yearOfStudy,
            String name,
            String displayName,
            boolean active,
            Instant createdAt) {
    }

    public record SectionRequest(
            @NotNull UUID branchId,
            @Min(1) @Max(6) int yearOfStudy,
            @NotBlank @Size(max = 20) String name) {
    }

    public record SectionUpdateRequest(
            @Min(1) @Max(6) int yearOfStudy,
            @NotBlank @Size(max = 20) String name) {
    }

    public record ClassSectionDto(
            UUID id,
            String name,
            UUID sectionId,
            UUID branchId,
            String branchCode,
            String branchName,
            UUID departmentId,
            String departmentCode,
            String departmentName,
            UUID academicYearId,
            String academicYearName,
            UUID semesterId,
            int semesterNumber,
            UUID batchId,
            String batchName,
            int yearOfStudy,
            String sectionName,
            boolean active,
            UUID mentorUserId,
            String mentorName,
            String mentorUsername,
            Instant mentorAssignedAt,
            Instant createdAt) {
    }

    public record ClassSectionRequest(
            @NotNull UUID sectionId,
            @NotNull UUID semesterId,
            @NotNull UUID batchId,
            @NotBlank @Size(max = 120) String name) {
    }

    public record ClassSectionUpdateRequest(
            @NotBlank @Size(max = 120) String name) {
    }

    public record AssignMentorRequest(
            @NotNull UUID mentorUserId) {
    }

    public record MentorAssignmentDto(
            UUID id,
            UUID classSectionId,
            String classSectionName,
            UUID mentorUserId,
            String mentorName,
            String mentorUsername,
            Instant assignedAt,
            Instant endedAt,
            String endReason) {
    }
}
