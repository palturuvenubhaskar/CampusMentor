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
@Table(name = "semester_result")
public class SemesterResult {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(precision = 5, scale = 4)
    private BigDecimal sgpa;

    @Column(name = "total_credits", nullable = false, precision = 6, scale = 1)
    private BigDecimal totalCredits = BigDecimal.ZERO;

    @Column(name = "earned_credits", nullable = false, precision = 6, scale = 1)
    private BigDecimal earnedCredits = BigDecimal.ZERO;

    @Column(name = "backlog_count", nullable = false)
    private int backlogCount;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt = Instant.now();

    protected SemesterResult() {
    }

    public SemesterResult(UUID studentId, UUID classSectionId) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.calculatedAt = Instant.now();
    }

    public void updateSummary(
            BigDecimal sgpa,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int backlogCount,
            boolean published) {
        this.sgpa = sgpa;
        this.totalCredits = totalCredits;
        this.earnedCredits = earnedCredits;
        this.backlogCount = backlogCount;
        this.published = published;
        this.calculatedAt = Instant.now();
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

    public BigDecimal getSgpa() {
        return sgpa;
    }

    public BigDecimal getTotalCredits() {
        return totalCredits;
    }

    public BigDecimal getEarnedCredits() {
        return earnedCredits;
    }

    public int getBacklogCount() {
        return backlogCount;
    }

    public boolean isPublished() {
        return published;
    }

    public Instant getCalculatedAt() {
        return calculatedAt;
    }
}
