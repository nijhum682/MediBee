package com.medibee.patientmedicalservice.consultation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConsultationServiceTest {

    @Mock
    private ConsultationRepository repository;

    @Mock
    private ClinicalAuthorizationClient clinicalAuthClient;

    private ConsultationService service;

    @BeforeEach
    void setUp() {
        service = new ConsultationService(repository, clinicalAuthClient);
    }

    @Test
    void treatingDoctorCanCreateConsultationRecord() {
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(doctorId, "DOCTOR");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, patientId, doctorId, "IN_CONSULTATION")));
        when(repository.findByAppointmentId(appointmentId)).thenReturn(Optional.empty());
        when(repository.save(any(ConsultationRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        UpsertConsultationRequest request = new UpsertConsultationRequest(
                "Persistent cough", "Lungs clear, mild throat irritation", "Viral URTI", "Rest and fluids", "COMPLETED");

        ConsultationResponse response = service.upsertConsultation(doctor, appointmentId, request);

        assertNotNull(response.id());
        assertEquals(patientId, response.patientIdentityId());
        assertEquals("COMPLETED", response.visitStatus());
        verify(repository).save(any(ConsultationRecord.class));
    }

    @Test
    void blocksAnotherDoctorFromWritingConsultation() {
        UUID treatingDoctorId = UUID.randomUUID();
        UUID otherDoctorId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        AuthenticatedUser otherDoctor = new AuthenticatedUser(otherDoctorId, "DOCTOR");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(
                        appointmentId, UUID.randomUUID(), treatingDoctorId, "IN_CONSULTATION")));

        UpsertConsultationRequest request = new UpsertConsultationRequest(
                "Headache", "Notes", null, null, "COMPLETED");

        assertThrows(ForbiddenException.class, () -> service.upsertConsultation(otherDoctor, appointmentId, request));
        verify(repository, never()).save(any());
    }

    @Test
    void blocksNonDoctorFromCreatingConsultation() {
        AuthenticatedUser patient = new AuthenticatedUser(UUID.randomUUID(), "PATIENT");
        UpsertConsultationRequest request = new UpsertConsultationRequest(
                "Fever", "Notes", null, null, null);

        assertThrows(ForbiddenException.class, () -> service.upsertConsultation(patient, UUID.randomUUID(), request));
    }

    @Test
    void rejectsCancelledAppointment() {
        UUID doctorId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(doctorId, "DOCTOR");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, UUID.randomUUID(), doctorId, "CANCELLED")));

        UpsertConsultationRequest request = new UpsertConsultationRequest(
                "Fever", "Notes", null, null, null);

        assertThrows(BadRequestException.class, () -> service.upsertConsultation(doctor, appointmentId, request));
    }

    @Test
    void enforcesPatientIsolationOnConsultationHistory() {
        UUID ownerId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();
        AuthenticatedUser otherPatient = new AuthenticatedUser(otherPatientId, "PATIENT");

        assertThrows(ForbiddenException.class, () -> service.getConsultationsByPatient(otherPatient, ownerId));

        ConsultationRecord record = new ConsultationRecord(
                UUID.randomUUID(), UUID.randomUUID(), ownerId, UUID.randomUUID(),
                "Fever", "Rest", "Viral", null, "COMPLETED", Instant.now(), Instant.now());
        when(repository.findByPatientIdentityId(ownerId)).thenReturn(List.of(record));

        List<ConsultationResponse> own = service.getConsultationsByPatient(
                new AuthenticatedUser(ownerId, "PATIENT"), ownerId);
        assertEquals(1, own.size());
    }
}
