package com.ccmms.leave;

import com.ccmms.attendance.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class LeaveDtos {

    private LeaveDtos() {
    }

    public record LeaveDocumentDto(
            UUID id,
            String filename,
            String contentType,
            long sizeBytes,
            Instant uploadedAt) {
    }

    public record LeaveDecisionHistoryDto(
            UUID id,
            LeaveDecisionAction action,
            LeaveStatus previousStatus,
            LeaveStatus newStatus,
            String actorUsername,
            String remarks,
            Instant actedAt) {
    }

    public record LeaveConflictDto(
            UUID id,
            LocalDate conflictDate,
            AttendanceStatus existingStatus,
            ConflictResolution resolution,
            String resolvedByUsername,
            String resolutionReason,
            Instant resolvedAt) {
    }

    public record LeaveRequestDto(
            UUID id,
            UUID studentId,
            String studentName,
            String admissionNumber,
            String rollNumber,
            UUID classSectionId,
            String classSectionName,
            LocalDate startDate,
            LocalDate endDate,
            long dayCount,
            String reason,
            LeaveStatus status,
            LeaveDocumentDto supportingDocument,
            String reviewedByUsername,
            Instant reviewedAt,
            String reviewerRemarks,
            String cancelledByUsername,
            Instant cancelledAt,
            String cancellationReason,
            Instant createdAt,
            Instant updatedAt,
            List<LeaveConflictDto> conflicts,
            List<LeaveDecisionHistoryDto> history) {
    }

    public record LeaveDecisionRequest(@Size(max = 1000) String remarks) {
    }

    public record LeaveRejectRequest(@NotBlank @Size(max = 1000) String remarks) {
    }

    public record ResolveConflictRequest(
            @NotNull ConflictResolution resolution,
            @NotBlank @Size(max = 500) String reason) {
    }

    public record AdjustLeaveDatesRequest(
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            @NotBlank @Size(max = 500) String reason) {
    }

    public record CancelLeaveRequest(@Size(max = 500) String reason) {
    }

    public record ReverseLeaveRequest(@NotBlank @Size(max = 500) String reason) {
    }
}
