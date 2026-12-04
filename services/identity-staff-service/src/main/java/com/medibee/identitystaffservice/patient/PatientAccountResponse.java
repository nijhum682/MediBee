package com.medibee.identitystaffservice.patient;

import java.time.Instant;
import java.util.UUID;

public record PatientAccountResponse(
        UUID id,
        String fullName,
        String email,
        String phone,
        String role,
        String status,
        Instant createdAt) {

    public static PatientAccountResponse from(PatientAccount account) {
        return new PatientAccountResponse(
                account.getId(),
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                account.getRole(),
                account.getStatus(),
                account.getCreatedAt());
    }
}
