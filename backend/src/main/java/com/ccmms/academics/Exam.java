package com.ccmms.academics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "exam")
public class Exam {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "subject_offering_id", nullable = false)
    private UUID subjectOfferingId;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "exam_type", nullable = false, length = 30)
    private ExamType examType;

    @Column(name = "max_marks", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxMarks;

    @Column(name = "weightage_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightagePercent;

    @Column(name = "exam_date")
    private LocalDate examDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 30)
    private ExamVerificationStatus verificationStatus = ExamVerificationStatus.DRAFT;

    @Column(name = "submitted_by_user_id")
    private UUID submittedByUserId;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "verified_by_user_id")
    private UUID verifiedByUserId;

    @Column(name = "verified_by_username", length = 60)
    private String verifiedByUsername;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verification_remarks", length = 1000)
    private String verificationRemarks;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Exam() {
    }

    public Exam(
            UUID subjectOfferingId,
            String name,
            ExamType examType,
            BigDecimal maxMarks,
            BigDecimal weightagePercent,
            LocalDate examDate) {
        this.subjectOfferingId = subjectOfferingId;
        this.name = name;
        this.examType = examType;
        this.maxMarks = maxMarks;
        this.weightagePercent = weightagePercent;
        this.examDate = examDate;
        this.verificationStatus = ExamVerificationStatus.DRAFT;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void submitForVerification(UUID actorUserId) {
        this.verificationStatus = ExamVerificationStatus.SUBMITTED;
        this.submittedByUserId = actorUserId;
        this.submittedAt = Instant.now();
        this.updatedAt = this.submittedAt;
    }

    public void verify(UUID hodUserId, String hodUsername, String remarks) {
        this.verificationStatus = ExamVerificationStatus.VERIFIED;
        this.verifiedByUserId = hodUserId;
        this.verifiedByUsername = hodUsername;
        this.verifiedAt = Instant.now();
        this.verificationRemarks = remarks;
        this.updatedAt = this.verifiedAt;
    }

    public void returnForCorrection(UUID hodUserId, String hodUsername, String remarks) {
        this.verificationStatus = ExamVerificationStatus.RETURNED;
        this.verifiedByUserId = hodUserId;
        this.verifiedByUsername = hodUsername;
        this.verifiedAt = Instant.now();
        this.verificationRemarks = remarks;
        this.updatedAt = this.verifiedAt;
    }

    public void reopenToDraft(String remarks) {
        this.verificationStatus = ExamVerificationStatus.DRAFT;
        this.verificationRemarks = remarks;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSubjectOfferingId() {
        return subjectOfferingId;
    }

    public String getName() {
        return name;
    }

    public ExamType getExamType() {
        return examType;
    }

    public BigDecimal getMaxMarks() {
        return maxMarks;
    }

    public BigDecimal getWeightagePercent() {
        return weightagePercent;
    }

    public LocalDate getExamDate() {
        return examDate;
    }

    public ExamVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public UUID getSubmittedByUserId() {
        return submittedByUserId;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public UUID getVerifiedByUserId() {
        return verifiedByUserId;
    }

    public String getVerifiedByUsername() {
        return verifiedByUsername;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public String getVerificationRemarks() {
        return verificationRemarks;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
