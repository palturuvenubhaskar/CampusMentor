package com.ccmms.leave;

import com.ccmms.attendance.AttendanceStatus;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "leave_attendance_conflict")
public class LeaveAttendanceConflict {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "leave_request_id", nullable = false)
    private UUID leaveRequestId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "conflict_date", nullable = false)
    private LocalDate conflictDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "existing_status", nullable = false, length = 1)
    private AttendanceStatus existingStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConflictResolution resolution = ConflictResolution.PENDING;

    @Column(name = "resolved_by_user_id")
    private UUID resolvedByUserId;

    @Column(name = "resolved_by_username", length = 60)
    private String resolvedByUsername;

    @Column(name = "resolution_reason", length = 500)
    private String resolutionReason;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected LeaveAttendanceConflict() {
    }

    public LeaveAttendanceConflict(
            UUID leaveRequestId,
            UUID studentId,
            UUID classSectionId,
            LocalDate conflictDate,
            AttendanceStatus existingStatus) {
        this.leaveRequestId = leaveRequestId;
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.conflictDate = conflictDate;
        this.existingStatus = existingStatus;
        this.resolution = ConflictResolution.PENDING;
        this.createdAt = Instant.now();
    }

    public void resolve(
            ConflictResolution resolution, UUID actorUserId, String actorUsername, String reason) {
        this.resolution = resolution;
        this.resolvedByUserId = actorUserId;
        this.resolvedByUsername = actorUsername;
        this.resolutionReason = reason;
        this.resolvedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLeaveRequestId() {
        return leaveRequestId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getClassSectionId() {
        return classSectionId;
    }

    public LocalDate getConflictDate() {
        return conflictDate;
    }

    public AttendanceStatus getExistingStatus() {
        return existingStatus;
    }

    public ConflictResolution getResolution() {
        return resolution;
    }

    public UUID getResolvedByUserId() {
        return resolvedByUserId;
    }

    public String getResolvedByUsername() {
        return resolvedByUsername;
    }

    public String getResolutionReason() {
        return resolutionReason;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
