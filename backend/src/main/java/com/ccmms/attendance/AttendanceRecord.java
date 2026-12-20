package com.ccmms.attendance;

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
@Table(name = "attendance_record")
public class AttendanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 1)
    private AttendanceStatus status;

    @Column(name = "marked_by_user_id")
    private UUID markedByUserId;

    @Column(name = "marked_at", nullable = false)
    private Instant markedAt = Instant.now();

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected AttendanceRecord() {
    }

    public AttendanceRecord(
            UUID studentId,
            UUID classSectionId,
            LocalDate attendanceDate,
            AttendanceStatus status,
            UUID actorUserId) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.attendanceDate = attendanceDate;
        this.status = status;
        this.markedByUserId = actorUserId;
        this.updatedByUserId = actorUserId;
        Instant now = Instant.now();
        this.markedAt = now;
        this.updatedAt = now;
    }

    public void changeStatus(AttendanceStatus status, UUID actorUserId) {
        this.status = status;
        this.updatedByUserId = actorUserId;
        this.updatedAt = Instant.now();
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

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public UUID getMarkedByUserId() {
        return markedByUserId;
    }

    public Instant getMarkedAt() {
        return markedAt;
    }

    public UUID getUpdatedByUserId() {
        return updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
