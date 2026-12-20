package com.ccmms.academics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "grade_band")
public class GradeBand {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "policy_id", nullable = false)
    private UUID policyId;

    @Column(name = "letter_grade", nullable = false, length = 10)
    private String letterGrade;

    @Column(name = "grade_point", nullable = false, precision = 4, scale = 2)
    private BigDecimal gradePoint;

    @Column(name = "min_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal minPercentage;

    @Column(name = "max_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxPercentage;

    @Column(nullable = false)
    private boolean passing;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected GradeBand() {
    }

    public GradeBand(
            UUID policyId,
            String letterGrade,
            BigDecimal gradePoint,
            BigDecimal minPercentage,
            BigDecimal maxPercentage,
            boolean passing,
            int sortOrder) {
        this.policyId = policyId;
        this.letterGrade = letterGrade;
        this.gradePoint = gradePoint;
        this.minPercentage = minPercentage;
        this.maxPercentage = maxPercentage;
        this.passing = passing;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPolicyId() {
        return policyId;
    }

    public String getLetterGrade() {
        return letterGrade;
    }

    public BigDecimal getGradePoint() {
        return gradePoint;
    }

    public BigDecimal getMinPercentage() {
        return minPercentage;
    }

    public BigDecimal getMaxPercentage() {
        return maxPercentage;
    }

    public boolean isPassing() {
        return passing;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
