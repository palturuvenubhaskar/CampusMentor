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
@Table(name = "subject_offering")
public class SubjectOffering {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "subject_id", nullable = false)
    private UUID subjectId;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal credits;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected SubjectOffering() {
    }

    public SubjectOffering(UUID classSectionId, UUID subjectId, BigDecimal credits, UUID createdByUserId) {
        this.classSectionId = classSectionId;
        this.subjectId = subjectId;
        this.credits = credits;
        this.createdByUserId = createdByUserId;
        this.createdAt = Instant.now();
    }

    public void setCredits(BigDecimal credits) {
        this.credits = credits;
    }

    public UUID getId() {
        return id;
    }

    public UUID getClassSectionId() {
        return classSectionId;
    }

    public UUID getSubjectId() {
        return subjectId;
    }

    public BigDecimal getCredits() {
        return credits;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
