package com.medibee.patientmedicalservice.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * Contract for verifying patient user IDs and fetching basic identity info from identity-staff-service.
 */
public interface IdentityVerificationClient {

    /**
     * Verifies whether the given identityUserId belongs to a valid active user in Identity service.
     */
    boolean verifyPatientIdentity(UUID identityUserId);

    /**
     * Fetches basic identity details for an active patient to initialize a clinical profile on first visit.
     */
    Optional<IdentityUserSummary> fetchPatientIdentity(UUID identityUserId);

    record IdentityUserSummary(UUID id, String fullName, String role, String status) {
    }
}
