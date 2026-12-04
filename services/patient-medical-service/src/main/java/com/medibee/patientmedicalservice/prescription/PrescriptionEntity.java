package com.medibee.patientmedicalservice.prescription;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "prescriptions")
public class PrescriptionEntity {

    @Id
    private UUID id;

    @Column(name = "appointment_id", nullable = false, unique = true)
    private UUID appointmentId;

    @Column(name = "patient_identity_id", nullable = false)
    private UUID patientIdentityId;

    @Column(name = "doctor_identity_id", nullable = false)
    private UUID doctorIdentityId;

    @Column(name = "diagnosis_summary", length = 500)
    private String diagnosisSummary;

    @Column(length = 1000)
    private String investigations;

    @Column(name = "follow_up", length = 255)
    private String followUp;

    @Column(name = "general_instructions", length = 1000)
    private String generalInstructions;

    @OneToMany(mappedBy = "prescription", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("sortOrder ASC")
    private List<PrescriptionItemEntity> items = new ArrayList<>();

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PrescriptionEntity() {
    }

    public static PrescriptionEntity fromDomain(Prescription p) {
        PrescriptionEntity entity = new PrescriptionEntity();
        entity.id = p.getId();
        entity.appointmentId = p.getAppointmentId();
        entity.patientIdentityId = p.getPatientIdentityId();
        entity.doctorIdentityId = p.getDoctorIdentityId();
        entity.diagnosisSummary = p.getDiagnosisSummary();
        entity.investigations = p.getInvestigations();
        entity.followUp = p.getFollowUp();
        entity.generalInstructions = p.getGeneralInstructions();
        entity.issuedAt = p.getIssuedAt();
        entity.updatedAt = p.getUpdatedAt();
        entity.items.clear();
        if (p.getItems() != null) {
            for (PrescriptionItem item : p.getItems()) {
                entity.items.add(PrescriptionItemEntity.fromDomain(entity, item));
            }
        }
        return entity;
    }

    public Prescription toDomain() {
        List<PrescriptionItem> domainItems = items.stream()
                .map(PrescriptionItemEntity::toDomain)
                .toList();
        return new Prescription(
                id,
                appointmentId,
                patientIdentityId,
                doctorIdentityId,
                diagnosisSummary,
                investigations,
                followUp,
                generalInstructions,
                domainItems,
                issuedAt,
                updatedAt);
    }
}
