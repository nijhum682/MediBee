package com.medibee.patientmedicalservice.consultation;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain model for a clinical consultation visit linked to an appointment.
 */
public class ConsultationRecord {

    private UUID id;
    private UUID appointmentId;
    private UUID patientIdentityId;
    private UUID doctorIdentityId;
    private String chiefComplaint;
    private String clinicalNotes;
    private String assessment;
    private String followUpInstructions;
    private String visitStatus;
    private Instant createdAt;
    private Instant updatedAt;

    public ConsultationRecord() {
    }

    public ConsultationRecord(
            UUID id,
            UUID appointmentId,
            UUID patientIdentityId,
            UUID doctorIdentityId,
            String chiefComplaint,
            String clinicalNotes,
            String assessment,
            String followUpInstructions,
            String visitStatus,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.appointmentId = appointmentId;
        this.patientIdentityId = patientIdentityId;
        this.doctorIdentityId = doctorIdentityId;
        this.chiefComplaint = chiefComplaint;
        this.clinicalNotes = clinicalNotes;
        this.assessment = assessment;
        this.followUpInstructions = followUpInstructions;
        this.visitStatus = visitStatus;
        this.createdAt = createdAt;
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

    public String getChiefComplaint() { return chiefComplaint; }
    public void setChiefComplaint(String chiefComplaint) { this.chiefComplaint = chiefComplaint; }

    public String getClinicalNotes() { return clinicalNotes; }
    public void setClinicalNotes(String clinicalNotes) { this.clinicalNotes = clinicalNotes; }

    public String getAssessment() { return assessment; }
    public void setAssessment(String assessment) { this.assessment = assessment; }

    public String getFollowUpInstructions() { return followUpInstructions; }
    public void setFollowUpInstructions(String followUpInstructions) { this.followUpInstructions = followUpInstructions; }

    public String getVisitStatus() { return visitStatus; }
    public void setVisitStatus(String visitStatus) { this.visitStatus = visitStatus; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
