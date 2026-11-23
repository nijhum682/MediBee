package com.medibee.patientmedicalservice.identity;

import java.util.Optional;
import java.util.UUID;

/**
 * Contract for verifying appointment ownership (Member 2) and doctor-assistant assignment (Member 1).
 */
public interface ClinicalAuthorizationClient {

    Optional<AppointmentSummary> verifyAppointment(UUID appointmentId);

    boolean isAssistantAssignedToDoctor(UUID assistantIdentityId, UUID doctorIdentityId);

    Optional<DoctorProfileSummary> fetchDoctorProfile(UUID doctorIdentityId);

    record AppointmentSummary(
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            String status) {
    }

    record DoctorProfileSummary(
            UUID doctorIdentityId,
            String fullName,
            String qualifications,
            String department,
            String bmdcNumber) {
    }
}
