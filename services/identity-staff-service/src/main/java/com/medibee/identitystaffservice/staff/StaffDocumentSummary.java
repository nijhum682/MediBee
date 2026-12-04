package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.UUID;

public record StaffDocumentSummary(
        UUID id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        String storageKey,
        Instant uploadedAt
) {
    public static StaffDocumentSummary from(StaffDocument doc) {
        return new StaffDocumentSummary(
                doc.getId(),
                doc.getOriginalFilename(),
                doc.getContentType(),
                doc.getSizeBytes(),
                doc.getStorageKey(),
                doc.getUploadedAt()
        );
    }
}
