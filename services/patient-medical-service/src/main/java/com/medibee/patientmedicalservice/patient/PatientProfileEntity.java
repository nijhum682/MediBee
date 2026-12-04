package com.medibee.patientmedicalservice.patient;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA entity mapped to patient_profiles in medical_db.
 */
@Entity
@Table(name = "patient_profiles")
public class PatientProfileEntity {

    @Id
    private UUID id;

    @Column(name = "identity_user_id", nullable = false, unique = true)
    private UUID identityUserId;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String gender;

    @Column(name = "blood_group", length = 10)
    private String bloodGroup;

    @Column(length = 30)
    private String phone;

    @Column(length = 255)
    private String address;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 30)
    private String emergencyContactPhone;

    @Column(length = 500)
    private String allergies;

    @Column(name = "chronic_conditions", length = 500)
    private String chronicConditions;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PatientProfileEntity() {
    }

    public static PatientProfileEntity fromDomain(PatientProfile profile) {
        PatientProfileEntity entity = new PatientProfileEntity();
        entity.id = profile.getId();
        entity.identityUserId = profile.getIdentityUserId();
        entity.fullName = profile.getFullName();
        entity.dateOfBirth = profile.getDateOfBirth();
        entity.gender = profile.getGender();
        entity.bloodGroup = profile.getBloodGroup();
        entity.phone = profile.getPhone();
        entity.address = profile.getAddress();
        entity.emergencyContactName = profile.getEmergencyContactName();
        entity.emergencyContactPhone = profile.getEmergencyContactPhone();
        entity.allergies = profile.getAllergies();
        entity.chronicConditions = profile.getChronicConditions();
        entity.createdAt = profile.getCreatedAt();
        entity.updatedAt = profile.getUpdatedAt();
        return entity;
    }

    public PatientProfile toDomain() {
        return new PatientProfile(
                id,
                identityUserId,
                fullName,
                dateOfBirth,
                gender,
                bloodGroup,
                phone,
                address,
                emergencyContactName,
                emergencyContactPhone,
                allergies,
                chronicConditions,
                createdAt,
                updatedAt);
    }
}
