package com.medibee.patientmedicalservice.prescription;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response representation of an electronic prescription with dynamic doctor, patient, and visit context.
 */
public record PrescriptionResponse(
        UUID id,
        String referenceCode,
        String hospitalName,
        UUID appointmentId,
        UUID patientIdentityId,
        UUID doctorIdentityId,
        String doctorName,
        String doctorQualifications,
        String doctorDepartment,
        String doctorBmdcNumber,
        String patientName,
        String patientGender,
        String patientAge,
        String patientWeight,
        List<String> chiefComplaints,
        List<String> investigations,
        String diagnosisSummary,
        String followUp,
        String generalInstructions,
        List<PrescriptionItem> items,
        Instant issuedAt,
        Instant updatedAt
) {
    public static final String HOSPITAL_NAME = "MediBee Hospital, Khulna";

    public static PrescriptionResponse from(Prescription p) {
        return from(p, null, null, null, null, null, null, null, null, List.of());
    }

    public static PrescriptionResponse from(
            Prescription p,
            String doctorName,
            String doctorQualifications,
            String doctorDepartment,
            String doctorBmdcNumber,
            String patientName,
            String patientGender,
            String patientAge,
            String patientWeight,
            List<String> chiefComplaints) {
        String ref = p.getId() == null
                ? ""
                : p.getId().toString().replace("-", "").substring(0, 10).toUpperCase();
        return new PrescriptionResponse(
                p.getId(),
                ref,
                HOSPITAL_NAME,
                p.getAppointmentId(),
                p.getPatientIdentityId(),
                p.getDoctorIdentityId(),
                doctorName,
                doctorQualifications,
                doctorDepartment,
                doctorBmdcNumber,
                patientName,
                patientGender,
                patientAge,
                patientWeight,
                chiefComplaints == null ? List.of() : chiefComplaints,
                splitLines(p.getInvestigations()),
                p.getDiagnosisSummary(),
                p.getFollowUp(),
                p.getGeneralInstructions(),
                p.getItems() == null ? List.of() : p.getItems(),
                p.getIssuedAt(),
                p.getUpdatedAt());
    }

    public static List<String> splitLines(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(raw.split("[,\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
