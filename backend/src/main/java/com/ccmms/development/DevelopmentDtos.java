package com.ccmms.development;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class DevelopmentDtos {

    private DevelopmentDtos() {
    }

    public record EvidenceFileDto(
            UUID id,
            String filename,
            String contentType,
            long sizeBytes,
            Instant uploadedAt) {
    }

    public record DevelopmentRecordDto(
            UUID id,
            UUID studentId,
            String studentName,
            String classSectionId,
            String classSectionName,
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
            EvidenceFileDto evidence,
            String createdByUsername,
            Instant createdAt,
            Instant updatedAt) {
    }
}
