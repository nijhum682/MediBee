package com.medibee.patientmedicalservice.consultation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consultation_records")
public class ConsultationEntity {

    @Id
    private UUID id;

    @Column(name = "appointment_id", nullable = false, unique = true)
    private UUID appointmentId;

    @Column(name = "patient_identity_id", nullable = false)
    private UUID patientIdentityId;

    @Column(name = "doctor_identity_id", nullable = false)
    private UUID doctorIdentityId;

    @Column(name = "chief_complaint", nullable = false, length = 500)
    private String chiefComplaint;

    @Column(name = "clinical_notes", nullable = false, length = 2000)
    private String clinicalNotes;

    @Column(length = 1000)
    private String assessment;

    @Column(name = "follow_up_instructions", length = 1000)
    private String followUpInstructions;

    @Column(name = "visit_status", nullable = false, length = 30)
    private String visitStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ConsultationEntity() {
    }

    public static ConsultationEntity fromDomain(ConsultationRecord r) {
        ConsultationEntity entity = new ConsultationEntity();
        entity.id = r.getId();
        entity.appointmentId = r.getAppointmentId();
        entity.patientIdentityId = r.getPatientIdentityId();
        entity.doctorIdentityId = r.getDoctorIdentityId();
        entity.chiefComplaint = r.getChiefComplaint();
        entity.clinicalNotes = r.getClinicalNotes();
        entity.assessment = r.getAssessment();
        entity.followUpInstructions = r.getFollowUpInstructions();
        entity.visitStatus = r.getVisitStatus();
        entity.createdAt = r.getCreatedAt();
        entity.updatedAt = r.getUpdatedAt();
        return entity;
    }

    public ConsultationRecord toDomain() {
        return new ConsultationRecord(
                id,
                appointmentId,
                patientIdentityId,
                doctorIdentityId,
                chiefComplaint,
                clinicalNotes,
                assessment,
                followUpInstructions,
                visitStatus,
                createdAt,
                updatedAt);
    }
}
