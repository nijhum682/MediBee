package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StaffAccountResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        StaffRole role,
        AccountStatus status,
        String bmdcNumber,
        String specialization,
        String department,
        List<StaffDocumentSummary> documents,
        Instant createdAt
) {
    public static StaffAccountResponse from(StaffAccount account, List<StaffDocument> documents) {
        return new StaffAccountResponse(
                account.getId(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.getStatus(),
                account.getBmdcNumber(),
                account.getSpecialization(),
                account.getDepartment(),
                documents.stream().map(StaffDocumentSummary::from).toList(),
                account.getCreatedAt()
        );
    }
}
