package com.ccmms.files;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "file_metadata")
public class FileMetadata {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_student_id")
    private UUID ownerStudentId;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "object_key", nullable = false, unique = true, length = 255)
    private String objectKey;

    @Column(name = "content_type", nullable = false, length = 120)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "uploaded_by_user_id")
    private UUID uploadedByUserId;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt = Instant.now();

    @Column(name = "access_classification", nullable = false, length = 40)
    private String accessClassification = "PRIVATE";

    protected FileMetadata() {
    }

    public FileMetadata(
            UUID ownerStudentId,
            String category,
            String originalFilename,
            String objectKey,
            String contentType,
            long sizeBytes,
            UUID uploadedByUserId) {
        this.ownerStudentId = ownerStudentId;
        this.category = category;
        this.originalFilename = originalFilename;
        this.objectKey = objectKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.uploadedByUserId = uploadedByUserId;
        this.uploadedAt = Instant.now();
        this.accessClassification = "PRIVATE";
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerStudentId() {
        return ownerStudentId;
    }

    public String getCategory() {
        return category;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public UUID getUploadedByUserId() {
        return uploadedByUserId;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }

    public String getAccessClassification() {
        return accessClassification;
    }
}
