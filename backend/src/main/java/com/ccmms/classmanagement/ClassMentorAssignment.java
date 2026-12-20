package com.ccmms.classmanagement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "class_mentor_assignment")
public class ClassMentorAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "mentor_user_id", nullable = false)
    private UUID mentorUserId;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "assigned_by_user_id")
    private UUID assignedByUserId;

    @Column(name = "end_reason", length = 300)
    private String endReason;

    protected ClassMentorAssignment() {
    }

    public ClassMentorAssignment(UUID classSectionId, UUID mentorUserId, UUID assignedByUserId) {
        this.classSectionId = classSectionId;
        this.mentorUserId = mentorUserId;
        this.assignedByUserId = assignedByUserId;
        this.assignedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getClassSectionId() {
        return classSectionId;
    }

    public UUID getMentorUserId() {
        return mentorUserId;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void end(String reason) {
        this.endedAt = Instant.now();
        this.endReason = reason;
    }

    public UUID getAssignedByUserId() {
        return assignedByUserId;
    }

    public String getEndReason() {
        return endReason;
    }
}
