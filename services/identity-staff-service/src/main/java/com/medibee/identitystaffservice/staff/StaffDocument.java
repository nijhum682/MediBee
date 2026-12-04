package com.medibee.identitystaffservice.staff;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "staff_documents")
public class StaffDocument {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID staffAccountId;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 120)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, length = 512)
    private String storageKey;

    @Column(nullable = false)
    private Instant uploadedAt;

    protected StaffDocument() {
    }

    public StaffDocument(
            UUID id,
            UUID staffAccountId,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String storageKey,
            Instant uploadedAt) {
        this.id = id;
        this.staffAccountId = staffAccountId;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.uploadedAt = uploadedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getStaffAccountId() {
        return staffAccountId;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
