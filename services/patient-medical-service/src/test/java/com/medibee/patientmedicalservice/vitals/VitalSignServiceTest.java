package com.medibee.patientmedicalservice.vitals;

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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class VitalSignServiceTest {

    @Mock
    private VitalSignRepository repository;

    @Mock
    private ClinicalAuthorizationClient clinicalAuthClient;

    private VitalSignService service;

    @BeforeEach
    void setUp() {
        service = new VitalSignService(repository, clinicalAuthClient);
    }

    @Test
    void assignedAssistantCanRecordVitals() {
        UUID assistantId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        AuthenticatedUser assistant = new AuthenticatedUser(assistantId, "ASSISTANT");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, patientId, doctorId, "CHECKED_IN")));
        when(clinicalAuthClient.isAssistantAssignedToDoctor(assistantId, doctorId)).thenReturn(true);
        when(repository.findByAppointmentId(appointmentId)).thenReturn(Optional.empty());
        when(repository.save(any(VitalSign.class))).thenAnswer(inv -> inv.getArgument(0));

        UpsertVitalSignRequest request = new UpsertVitalSignRequest(
                120, 80, 72, new BigDecimal("36.8"), new BigDecimal("64.50"), "Fever, Cough, Fatigue", "Stable");

        VitalSignResponse response = service.recordVitals(assistant, appointmentId, request);

        assertNotNull(response.id());
        assertEquals("120/80 mmHg", response.bloodPressureDisplay());
        assertEquals(72, response.pulseBpm());
        assertEquals(3, response.symptomsList().size());
        assertEquals(doctorId, response.doctorIdentityId());
        verify(repository).save(any(VitalSign.class));
    }

    @Test
    void unassignedAssistantCannotRecordVitals() {
        UUID assistantId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        UUID doctorId = UUID.randomUUID();
        AuthenticatedUser assistant = new AuthenticatedUser(assistantId, "ASSISTANT");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, UUID.randomUUID(), doctorId, "CHECKED_IN")));
        when(clinicalAuthClient.isAssistantAssignedToDoctor(assistantId, doctorId)).thenReturn(false);

        UpsertVitalSignRequest request = new UpsertVitalSignRequest(
                120, 80, 72, new BigDecimal("36.8"), new BigDecimal("64.50"), null);

        assertThrows(ForbiddenException.class, () -> service.recordVitals(assistant, appointmentId, request));
        verify(repository, never()).save(any());
    }

    @Test
    void nonAssistantCannotRecordVitals() {
        AuthenticatedUser doctor = new AuthenticatedUser(UUID.randomUUID(), "DOCTOR");
        UpsertVitalSignRequest request = new UpsertVitalSignRequest(
                120, 80, 72, new BigDecimal("36.8"), new BigDecimal("64.50"), null);

        assertThrows(ForbiddenException.class, () -> service.recordVitals(doctor, UUID.randomUUID(), request));
    }

    @Test
    void rejectsDiastolicGreaterOrEqualToSystolic() {
        AuthenticatedUser assistant = new AuthenticatedUser(UUID.randomUUID(), "ASSISTANT");
        UpsertVitalSignRequest request = new UpsertVitalSignRequest(
                80, 90, 72, new BigDecimal("36.8"), new BigDecimal("64.50"), null);

        assertThrows(BadRequestException.class, () -> service.recordVitals(assistant, UUID.randomUUID(), request));
    }

    @Test
    void treatingDoctorCanViewVisitVitalsWhileAnotherDoctorIsBlocked() {
        UUID appointmentId = UUID.randomUUID();
        UUID treatingDoctorId = UUID.randomUUID();
        UUID otherDoctorId = UUID.randomUUID();

        VitalSign stored = new VitalSign(
                UUID.randomUUID(), appointmentId, UUID.randomUUID(), treatingDoctorId, UUID.randomUUID(),
                118, 76, 70, new BigDecimal("36.6"), new BigDecimal("60.00"), null, Instant.now(), Instant.now());

        when(repository.findByAppointmentId(appointmentId)).thenReturn(Optional.of(stored));

        VitalSignResponse response = service.getVitalsByAppointment(
                new AuthenticatedUser(treatingDoctorId, "DOCTOR"), appointmentId);
        assertEquals("118/76 mmHg", response.bloodPressureDisplay());

        assertThrows(ForbiddenException.class, () -> service.getVitalsByAppointment(
                new AuthenticatedUser(otherDoctorId, "DOCTOR"), appointmentId));
    }
}
