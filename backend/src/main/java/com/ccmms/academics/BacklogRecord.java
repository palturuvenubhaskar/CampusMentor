package com.ccmms.academics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "backlog_record")
public class BacklogRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "subject_offering_id", nullable = false)
    private UUID subjectOfferingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BacklogStatus status = BacklogStatus.OPEN;

    @Column(length = 500)
    private String remarks;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt = Instant.now();

    @Column(name = "cleared_at")
    private Instant clearedAt;

    protected BacklogRecord() {
    }

    public BacklogRecord(UUID studentId, UUID classSectionId, UUID subjectOfferingId, String remarks) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.subjectOfferingId = subjectOfferingId;
        this.status = BacklogStatus.OPEN;
        this.remarks = remarks;
        this.recordedAt = Instant.now();
    }

    public void reopen(String remarks) {
        this.status = BacklogStatus.OPEN;
        this.remarks = remarks;
        this.clearedAt = null;
    }

    public void clear(String remarks) {
        this.status = BacklogStatus.CLEARED;
        this.remarks = remarks;
        this.clearedAt = Instant.now();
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

    public UUID getSubjectOfferingId() {
        return subjectOfferingId;
    }

    public BacklogStatus getStatus() {
        return status;
    }

    public String getRemarks() {
        return remarks;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public Instant getClearedAt() {
        return clearedAt;
    }
}
