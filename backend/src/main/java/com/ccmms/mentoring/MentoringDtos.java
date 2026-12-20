package com.ccmms.mentoring;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class MentoringDtos {

    private MentoringDtos() {
    }

    public record MentoringActionItemDto(
            UUID id,
            String title,
            LocalDate dueDate,
            MentoringStatus status,
            Instant completedAt) {
    }

    /**
     * Staff-scoped mentoring session (Mentor, HOD, Admin) including private internalNotes.
     */
    public record MentoringSessionDto(
            UUID id,
            UUID studentId,
            String studentName,
            String rollNumber,
            UUID classSectionId,
            String classSectionName,
            String mentorUsername,
            LocalDate sessionDate,
            MeetingType meetingType,
            String discussionSummary,
            String internalNotes,
            String studentActionPlan,
            boolean shareWithStudent,
            LocalDate followUpDate,
            MentoringStatus status,
            Instant createdAt,
            Instant updatedAt,
            List<MentoringActionItemDto> actionItems) {
    }

    /**
     * Student-scoped view: explicitly omits internalNotes and hidden sessions.
     */
    public record StudentMentoringSessionDto(
            UUID id,
            String classSectionName,
            String mentorUsername,
            LocalDate sessionDate,
            MeetingType meetingType,
            String studentActionPlan,
            LocalDate followUpDate,
            MentoringStatus status,
            List<MentoringActionItemDto> actionItems) {
    }

    public record ActionItemInput(
            @NotBlank @Size(max = 250) String title,
            LocalDate dueDate) {
    }

    public record CreateMentoringSessionRequest(
            @NotNull LocalDate sessionDate,
            @NotNull MeetingType meetingType,
            @NotBlank @Size(max = 2000) String discussionSummary,
            @Size(max = 2000) String internalNotes,
            @Size(max = 2000) String studentActionPlan,
            boolean shareWithStudent,
            LocalDate followUpDate,
            MentoringStatus status,
            List<@Valid ActionItemInput> actionItems) {
    }

    public record UpdateMentoringSessionRequest(
            @NotNull LocalDate sessionDate,
            @NotNull MeetingType meetingType,
            @NotBlank @Size(max = 2000) String discussionSummary,
            @Size(max = 2000) String internalNotes,
            @Size(max = 2000) String studentActionPlan,
            boolean shareWithStudent,
            LocalDate followUpDate,
            @NotNull MentoringStatus status) {
    }

    public record UpdateActionItemStatusRequest(@NotNull MentoringStatus status) {
    }
}
