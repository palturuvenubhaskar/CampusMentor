package com.ccmms.academics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mark_audit")
public class MarkAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "previous_marks", precision = 6, scale = 2)
    private BigDecimal previousMarks;

    @Column(name = "previous_absent")
    private Boolean previousAbsent;

    @Column(name = "new_marks", precision = 6, scale = 2)
    private BigDecimal newMarks;

    @Column(name = "new_absent", nullable = false)
    private boolean newAbsent;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_username", length = 60)
    private String actorUsername;

    @Column(length = 500)
    private String reason;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt = Instant.now();

    protected MarkAudit() {
    }

    public MarkAudit(
            UUID examId,
            UUID studentId,
            BigDecimal previousMarks,
            Boolean previousAbsent,
            BigDecimal newMarks,
            boolean newAbsent,
            UUID actorUserId,
            String actorUsername,
            String reason) {
        this.examId = examId;
        this.studentId = studentId;
        this.previousMarks = previousMarks;
        this.previousAbsent = previousAbsent;
        this.newMarks = newMarks;
        this.newAbsent = newAbsent;
        this.actorUserId = actorUserId;
        this.actorUsername = actorUsername;
        this.reason = reason;
        this.changedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getExamId() {
        return examId;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public BigDecimal getPreviousMarks() {
        return previousMarks;
    }

    public Boolean getPreviousAbsent() {
        return previousAbsent;
    }

    public BigDecimal getNewMarks() {
        return newMarks;
    }

    public boolean isNewAbsent() {
        return newAbsent;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public String getReason() {
        return reason;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
