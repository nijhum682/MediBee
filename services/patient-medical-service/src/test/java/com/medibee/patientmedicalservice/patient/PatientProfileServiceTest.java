package com.medibee.patientmedicalservice.patient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.patientmedicalservice.consultation.ConsultationRepository;
import com.medibee.patientmedicalservice.identity.IdentityVerificationClient;
import com.medibee.patientmedicalservice.prescription.PrescriptionRepository;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.NotFoundException;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PatientProfileServiceTest {

    @Mock
    private PatientProfileRepository repository;

    @Mock
    private IdentityVerificationClient identityVerificationClient;

    @Mock
    private ConsultationRepository consultationRepository;

    @Mock
    private PrescriptionRepository prescriptionRepository;

    private PatientProfileService service;

    @BeforeEach
    void setUp() {
        service = new PatientProfileService(
                repository, identityVerificationClient, consultationRepository, prescriptionRepository);
    }

    @Test
    void upsertOwnProfileCreatesNewProfileWhenAbsent() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(userId, "PATIENT");
        UpsertPatientProfileRequest request = new UpsertPatientProfileRequest(
                "  Amina Rahman  ",
                LocalDate.of(1996, 5, 14),
                "FEMALE",
                "O+",
                "+8801711000001",
                "Khulna",
                "Karim Rahman",
                "+8801711000002",
                "  ",
                "Asthma");

        when(identityVerificationClient.verifyPatientIdentity(userId)).thenReturn(true);
        when(repository.findByIdentityUserId(userId)).thenReturn(Optional.empty());
        when(repository.save(any(PatientProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        PatientProfileResponse response = service.upsertOwnProfile(actor, request);

        assertNotNull(response.id());
        assertEquals(userId, response.identityUserId());
        assertEquals("Amina Rahman", response.fullName());
        assertNull(response.allergies());
        assertEquals("Asthma", response.chronicConditions());
        verify(repository).save(any(PatientProfile.class));
    }

    @Test
    void upsertOwnProfileRejectsInvalidIdentity() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(userId, "PATIENT");
        UpsertPatientProfileRequest request = new UpsertPatientProfileRequest(
                "Test User", null, null, null, null, null, null, null, null, null);

        when(identityVerificationClient.verifyPatientIdentity(userId)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.upsertOwnProfile(actor, request));
        verify(repository, never()).save(any());
    }

    @Test
    void getOwnProfileThrowsNotFoundWhenMissing() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(userId, "PATIENT");
        when(repository.findByIdentityUserId(userId)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getOwnProfile(actor));
    }

    @Test
    void getProfileByIdentityUserIdBlocksDifferentPatient() {
        UUID actorId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(actorId, "PATIENT");

        assertThrows(ForbiddenException.class, () -> service.getProfileByIdentityUserId(actor, otherPatientId));
        verify(repository, never()).findByIdentityUserId(any());
    }

    @Test
    void getProfileByIdentityUserIdAllowsDoctorForVerifiedPatient() {
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(doctorId, "DOCTOR");
        PatientProfile stored = new PatientProfile(
                UUID.randomUUID(), patientId, "Patient One", null, "MALE", "A+",
                null, null, null, null, null, null, Instant.now(), Instant.now());

        when(identityVerificationClient.verifyPatientIdentity(patientId)).thenReturn(true);
        when(repository.findByIdentityUserId(patientId)).thenReturn(Optional.of(stored));

        PatientProfileResponse response = service.getProfileByIdentityUserId(doctor, patientId);

        assertEquals("Patient One", response.fullName());
        assertEquals(patientId, response.identityUserId());
    }

    @Test
    void getOwnHistoryReturnsEmptyClinicalListsWhenNoVisitsExist() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(userId, "PATIENT");
        when(repository.findByIdentityUserId(userId)).thenReturn(Optional.empty());

        PatientHistoryResponse history = service.getOwnHistory(actor);

        assertEquals(userId, history.identityUserId());
        assertNull(history.profile());
        assertEquals(0, history.visits().size());
        assertEquals(0, history.prescriptions().size());
    }

    @Test
    void getOwnProfileAutoInitializesFromIdentityWhenMissingLocally() {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser actor = new AuthenticatedUser(userId, "PATIENT");
        when(repository.findByIdentityUserId(userId)).thenReturn(Optional.empty());
        when(identityVerificationClient.fetchPatientIdentity(userId))
                .thenReturn(Optional.of(new IdentityVerificationClient.IdentityUserSummary(
                        userId, "Nadia Islam", "PATIENT", "ACTIVE")));
        when(repository.save(any(PatientProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        PatientProfileResponse response = service.getOwnProfile(actor);

        assertNotNull(response.id());
        assertEquals(userId, response.identityUserId());
        assertEquals("Nadia Islam", response.fullName());
        verify(repository).save(any(PatientProfile.class));
    }
}
