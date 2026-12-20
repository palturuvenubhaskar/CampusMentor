package com.ccmms.leave;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "leave_request")
public class LeaveRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "supporting_file_id")
    private UUID supportingFileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus status = LeaveStatus.PENDING;

    @Column(name = "reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "reviewed_by_username", length = 60)
    private String reviewedByUsername;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewer_remarks", length = 1000)
    private String reviewerRemarks;

    @Column(name = "cancelled_by_user_id")
    private UUID cancelledByUserId;

    @Column(name = "cancelled_by_username", length = 60)
    private String cancelledByUsername;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected LeaveRequest() {
    }

    public LeaveRequest(
            UUID studentId,
            UUID classSectionId,
            LocalDate startDate,
            LocalDate endDate,
            String reason,
            UUID supportingFileId) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.reason = reason;
        this.supportingFileId = supportingFileId;
        this.status = LeaveStatus.PENDING;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void decide(LeaveStatus newStatus, UUID reviewerUserId, String reviewerUsername, String remarks) {
        this.status = newStatus;
        this.reviewedByUserId = reviewerUserId;
        this.reviewedByUsername = reviewerUsername;
        this.reviewedAt = Instant.now();
        this.reviewerRemarks = remarks;
        this.updatedAt = this.reviewedAt;
    }

    public void updateDates(LocalDate startDate, LocalDate endDate) {
        this.startDate = startDate;
        this.endDate = endDate;
        this.updatedAt = Instant.now();
    }

    public void cancel(UUID actorUserId, String actorUsername, String cancellationReason) {
        this.status = LeaveStatus.CANCELLED;
        this.cancelledByUserId = actorUserId;
        this.cancelledByUsername = actorUsername;
        this.cancelledAt = Instant.now();
        this.cancellationReason = cancellationReason;
        this.updatedAt = this.cancelledAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getClassSectionId() {
        return classSectionId;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getReason() {
        return reason;
    }

    public UUID getSupportingFileId() {
        return supportingFileId;
    }

    public LeaveStatus getStatus() {
        return status;
    }

    public UUID getReviewedByUserId() {
        return reviewedByUserId;
    }

    public String getReviewedByUsername() {
        return reviewedByUsername;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }

    public String getReviewerRemarks() {
        return reviewerRemarks;
    }

    public UUID getCancelledByUserId() {
        return cancelledByUserId;
    }

    public String getCancelledByUsername() {
        return cancelledByUsername;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
