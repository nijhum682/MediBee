package com.medibee.identitystaffservice.staff;

import java.util.UUID;

public record StaffWorkspaceResponse(
        UUID staffId,
        String fullName,
        StaffRole role,
        AccountStatus status,
        String message
) {
}
