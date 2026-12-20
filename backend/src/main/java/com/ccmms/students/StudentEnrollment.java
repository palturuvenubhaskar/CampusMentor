package com.ccmms.students;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "student_enrollment")
public class StudentEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "roll_number", nullable = false, length = 40)
    private String rollNumber;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "enrolled_by_user_id")
    private UUID enrolledByUserId;

    @Column(name = "end_reason", length = 300)
    private String endReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StudentEnrollment() {
    }

    public StudentEnrollment(UUID studentId, UUID classSectionId, String rollNumber, UUID enrolledByUserId) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.rollNumber = rollNumber;
        this.enrolledByUserId = enrolledByUserId;
        this.startedAt = Instant.now();
    }

    public void end(String reason) {
        if (this.endedAt == null) {
            this.endedAt = Instant.now();
            this.endReason = reason;
        }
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

    public String getRollNumber() {
        return rollNumber;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public UUID getEnrolledByUserId() {
        return enrolledByUserId;
    }

    public String getEndReason() {
        return endReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
