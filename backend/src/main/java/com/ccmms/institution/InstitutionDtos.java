package com.ccmms.institution;

import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import com.ccmms.identity.IdentityDtos.UserDto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class InstitutionDtos {

    private InstitutionDtos() {
    }

    public record CodeNameRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 150) String name) {
    }

    public record DepartmentDto(
            UUID id,
            String code,
            String name,
            boolean active,
            UUID hodUserId,
            String hodName,
            String hodUsername,
            Instant createdAt) {
    }

    public record AssignHodRequest(@NotNull UUID hodUserId) {
    }

    public record HodAssignmentDto(
            UUID id,
            UUID departmentId,
            String departmentName,
            UUID hodUserId,
            String hodName,
            String hodUsername,
            Instant assignedAt,
            Instant endedAt,
            String endReason) {
    }

    public record BranchDto(
            UUID id,
            UUID departmentId,
            String departmentCode,
            String departmentName,
            String code,
            String name,
            boolean active,
            Instant createdAt) {
    }

    public record BranchRequest(
            @NotNull UUID departmentId,
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 150) String name) {
    }

    public record AcademicYearDto(
            UUID id,
            String name,
            LocalDate startDate,
            LocalDate endDate,
            boolean active,
            Instant createdAt) {
    }

    public record AcademicYearRequest(
            @NotBlank @Size(max = 40) String name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate) {
    }

    public record SemesterDto(
            UUID id,
            UUID academicYearId,
            String academicYearName,
            int number,
            boolean active,
            Instant createdAt) {
    }

    public record SemesterRequest(
            @NotNull UUID academicYearId,
            @Min(1) @Max(12) int number) {
    }

    public record BatchDto(
            UUID id,
            String name,
            int startYear,
            int endYear,
            boolean active,
            Instant createdAt) {
    }

    public record BatchRequest(
            @NotBlank @Size(max = 60) String name,
            @Min(2000) @Max(2200) int startYear,
            @Min(2000) @Max(2300) int endYear) {
    }

    public record SubjectDto(
            UUID id,
            String code,
            String name,
            UUID departmentId,
            String departmentName,
            BigDecimal credits,
            boolean active,
            Instant createdAt) {
    }

    public record SubjectRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 150) String name,
            UUID departmentId,
            @NotNull @DecimalMin("0.0") @DecimalMax("60.0") BigDecimal credits) {
    }

    public record HodDepartmentOverview(
            UUID departmentId,
            String departmentCode,
            String departmentName,
            String hodFullName,
            String hodUsername,
            List<BranchDto> branches,
            List<ClassSectionDto> classes,
            List<UserDto> faculty) {
    }
}
