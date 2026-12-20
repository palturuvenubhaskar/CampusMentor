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
@Table(name = "mark_record")
public class MarkRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "marks_obtained", precision = 6, scale = 2)
    private BigDecimal marksObtained;

    @Column(nullable = false)
    private boolean absent;

    @Column(length = 300)
    private String remarks;

    @Column(name = "entered_by_user_id")
    private UUID enteredByUserId;

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected MarkRecord() {
    }

    public MarkRecord(
            UUID examId,
            UUID studentId,
            BigDecimal marksObtained,
            boolean absent,
            String remarks,
            UUID actorUserId) {
        this.examId = examId;
        this.studentId = studentId;
        this.marksObtained = absent ? null : marksObtained;
        this.absent = absent;
        this.remarks = remarks;
        this.enteredByUserId = actorUserId;
        this.updatedByUserId = actorUserId;
        this.updatedAt = Instant.now();
    }

    public void updateScore(BigDecimal marksObtained, boolean absent, String remarks, UUID actorUserId) {
        this.marksObtained = absent ? null : marksObtained;
        this.absent = absent;
        this.remarks = remarks;
        this.updatedByUserId = actorUserId;
        this.updatedAt = Instant.now();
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

    public BigDecimal getMarksObtained() {
        return marksObtained;
    }

    public boolean isAbsent() {
        return absent;
    }

    public String getRemarks() {
        return remarks;
    }

    public UUID getEnteredByUserId() {
        return enteredByUserId;
    }

    public UUID getUpdatedByUserId() {
        return updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
