package com.medibee.patientmedicalservice.prescription;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Domain model for an electronic prescription issued by a treating doctor.
 */
public class Prescription {

    private UUID id;
    private UUID appointmentId;
    private UUID patientIdentityId;
    private UUID doctorIdentityId;
    private String diagnosisSummary;
    private String investigations;
    private String followUp;
    private String generalInstructions;
    private List<PrescriptionItem> items;
    private Instant issuedAt;
    private Instant updatedAt;

    public Prescription() {
    }

    public Prescription(
            UUID id,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            String diagnosisSummary,
            String generalInstructions,
            List<PrescriptionItem> items,
            Instant issuedAt,
            Instant updatedAt) {
        this(id, appointmentId, patientIdentityId, doctorIdentityId, diagnosisSummary,
                null, null, generalInstructions, items, issuedAt, updatedAt);
    }

    public Prescription(
            UUID id,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            String diagnosisSummary,
            String investigations,
            String followUp,
            String generalInstructions,
            List<PrescriptionItem> items,
            Instant issuedAt,
            Instant updatedAt) {
        this.id = id;
        this.appointmentId = appointmentId;
        this.patientIdentityId = patientIdentityId;
        this.doctorIdentityId = doctorIdentityId;
        this.diagnosisSummary = diagnosisSummary;
        this.investigations = investigations;
        this.followUp = followUp;
        this.generalInstructions = generalInstructions;
        this.items = items;
        this.issuedAt = issuedAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getAppointmentId() { return appointmentId; }
    public void setAppointmentId(UUID appointmentId) { this.appointmentId = appointmentId; }

    public UUID getPatientIdentityId() { return patientIdentityId; }
    public void setPatientIdentityId(UUID patientIdentityId) { this.patientIdentityId = patientIdentityId; }

    public UUID getDoctorIdentityId() { return doctorIdentityId; }
    public void setDoctorIdentityId(UUID doctorIdentityId) { this.doctorIdentityId = doctorIdentityId; }

    public String getDiagnosisSummary() { return diagnosisSummary; }
    public void setDiagnosisSummary(String diagnosisSummary) { this.diagnosisSummary = diagnosisSummary; }

    public String getInvestigations() { return investigations; }
    public void setInvestigations(String investigations) { this.investigations = investigations; }

    public String getFollowUp() { return followUp; }
    public void setFollowUp(String followUp) { this.followUp = followUp; }

    public String getGeneralInstructions() { return generalInstructions; }
    public void setGeneralInstructions(String generalInstructions) { this.generalInstructions = generalInstructions; }

    public List<PrescriptionItem> getItems() { return items; }
    public void setItems(List<PrescriptionItem> items) { this.items = items; }

    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
