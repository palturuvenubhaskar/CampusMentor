package com.ccmms.development;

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

@Entity
@Table(name = "student_development_record")
public class DevelopmentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DevelopmentCategory category;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 200)
    private String organization;

    @Column(length = 150)
    private String outcome;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "credential_id", length = 120)
    private String credentialId;

    @Column(length = 300)
    private String skills;

    @Column(length = 1500)
    private String description;

    @Column(nullable = false)
    private boolean published = true;

    @Column(name = "evidence_file_id")
    private UUID evidenceFileId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_by_username", length = 60)
    private String createdByUsername;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected DevelopmentRecord() {
    }

    public DevelopmentRecord(
            UUID studentId,
            UUID classSectionId,
            DevelopmentCategory category,
            String title,
            String organization,
            String outcome,
            LocalDate startDate,
            LocalDate endDate,
            String credentialId,
            String skills,
            String description,
            boolean published,
            UUID evidenceFileId,
            UUID createdByUserId,
            String createdByUsername) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.category = category;
        this.title = title;
        this.organization = organization;
        this.outcome = outcome;
        this.startDate = startDate;
        this.endDate = endDate;
        this.credentialId = credentialId;
        this.skills = skills;
        this.description = description;
        this.published = published;
        this.evidenceFileId = evidenceFileId;
        this.createdByUserId = createdByUserId;
        this.createdByUsername = createdByUsername;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(
            DevelopmentCategory category,
            String title,
            String organization,
            String outcome,
            LocalDate startDate,
            LocalDate endDate,
            String credentialId,
            String skills,
            String description,
            boolean published,
            UUID newEvidenceFileId) {
        this.category = category;
        this.title = title;
        this.organization = organization;
        this.outcome = outcome;
        this.startDate = startDate;
        this.endDate = endDate;
        this.credentialId = credentialId;
        this.skills = skills;
        this.description = description;
        this.published = published;
        if (newEvidenceFileId != null) {
            this.evidenceFileId = newEvidenceFileId;
        }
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

    public DevelopmentCategory getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getOrganization() {
        return organization;
    }

    public String getOutcome() {
        return outcome;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getCredentialId() {
        return credentialId;
    }

    public String getSkills() {
        return skills;
    }

    public String getDescription() {
        return description;
    }

    public boolean isPublished() {
        return published;
    }

    public UUID getEvidenceFileId() {
        return evidenceFileId;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public String getCreatedByUsername() {
        return createdByUsername;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
