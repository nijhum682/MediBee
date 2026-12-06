package com.medibee.patientmedicalservice.prescription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.patientmedicalservice.consultation.ConsultationRepository;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.PatientProfileRepository;
import com.medibee.patientmedicalservice.prescription.IssuePrescriptionRequest.PrescriptionItemRequest;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import com.medibee.patientmedicalservice.vitals.VitalSignRepository;
import java.nio.charset.StandardCharsets;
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
class PrescriptionServiceTest {

    @Mock
    private PrescriptionRepository repository;

    @Mock
    private ClinicalAuthorizationClient clinicalAuthClient;

    @Mock
    private PatientProfileRepository patientProfileRepository;

    @Mock
    private ConsultationRepository consultationRepository;

    @Mock
    private VitalSignRepository vitalSignRepository;

    private PrescriptionService service;

    @BeforeEach
    void setUp() {
        service = new PrescriptionService(
                repository,
                clinicalAuthClient,
                patientProfileRepository,
                consultationRepository,
                vitalSignRepository,
                new PrescriptionPdfRenderer());
    }

    @Test
    void treatingDoctorCanIssuePrescriptionAndRenderPdf() {
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(doctorId, "DOCTOR");

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, patientId, doctorId, "IN_CONSULTATION")));
        when(repository.findByAppointmentId(appointmentId)).thenReturn(Optional.empty());
        when(repository.save(any(Prescription.class))).thenAnswer(inv -> inv.getArgument(0));

        IssuePrescriptionRequest request = new IssuePrescriptionRequest(
                "Viral fever",
                "CBC with ESR, Dengue NS1 Ag",
                "3 Days",
                "Drink plenty of water",
                List.of(new PrescriptionItemRequest(
                        "Tab. Paracetamol", "500mg", "1+0+1", "5 days", "After meal")));

        PrescriptionResponse response = service.issuePrescription(doctor, appointmentId, request);

        assertNotNull(response.id());
        assertEquals("MediBee Hospital, Khulna", response.hospitalName());
        assertEquals(2, response.investigations().size());
        assertEquals("3 Days", response.followUp());
        assertEquals(1, response.items().size());
        assertEquals("Tab. Paracetamol", response.items().get(0).medicineName());
        verify(repository).save(any(Prescription.class));
    }

    @Test
    void nonDoctorCannotIssuePrescription() {
        AuthenticatedUser assistant = new AuthenticatedUser(UUID.randomUUID(), "ASSISTANT");
        IssuePrescriptionRequest request = new IssuePrescriptionRequest(
                "Fever",
                null,
                null,
                null,
                List.of(new PrescriptionItemRequest("Paracetamol", "500mg", "1+0+1", "3 days", null)));

        assertThrows(ForbiddenException.class,
                () -> service.issuePrescription(assistant, UUID.randomUUID(), request));
        verify(repository, never()).save(any());
    }

    @Test
    void anotherPatientCannotReadOrDownloadPrescriptionPdf() {
        UUID prescriptionId = UUID.randomUUID();
        UUID ownerPatientId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();

        Prescription stored = new Prescription(
                prescriptionId, UUID.randomUUID(), ownerPatientId, UUID.randomUUID(),
                "Viral fever", "CBC", "3 Days", "Rest",
                List.of(new PrescriptionItem(UUID.randomUUID(), "Paracetamol", "500mg", "1+0+1", "5 days", null, 0)),
                Instant.now(), Instant.now());

        when(repository.findById(prescriptionId)).thenReturn(Optional.of(stored));

        assertThrows(ForbiddenException.class, () -> service.getPrescriptionById(
                new AuthenticatedUser(otherPatientId, "PATIENT"), prescriptionId));
        assertThrows(ForbiddenException.class, () -> service.renderPrescriptionPdf(
                new AuthenticatedUser(otherPatientId, "PATIENT"), prescriptionId));

        byte[] pdf = service.renderPrescriptionPdf(new AuthenticatedUser(ownerPatientId, "PATIENT"), prescriptionId);
        String pdfText = new String(pdf, StandardCharsets.US_ASCII);
        assertTrue(pdfText.startsWith("%PDF-1.4"));
        assertTrue(pdfText.contains("/MediaBox [0 0 595 842]"));
        assertTrue(pdfText.contains("Assessment:"));
        assertTrue(pdfText.contains("Paracetamol 500mg"));
    }

    @Test
    void retryingIssuePrescriptionUpdatesExistingWithoutDuplicate() {
        UUID doctorId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        UUID appointmentId = UUID.randomUUID();
        UUID existingRxId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(doctorId, "DOCTOR");

        Prescription existing = new Prescription(
                existingRxId, appointmentId, patientId, doctorId,
                "Old diagnosis", null, null, null, List.of(), Instant.now(), Instant.now());

        when(clinicalAuthClient.verifyAppointment(appointmentId))
                .thenReturn(Optional.of(new AppointmentSummary(appointmentId, patientId, doctorId, "IN_CONSULTATION")));
        when(repository.findByAppointmentId(appointmentId)).thenReturn(Optional.of(existing));
        when(repository.save(any(Prescription.class))).thenAnswer(inv -> inv.getArgument(0));

        IssuePrescriptionRequest retryRequest = new IssuePrescriptionRequest(
                "Updated diagnosis",
                "CBC",
                "5 Days",
                "Rest",
                List.of(new PrescriptionItemRequest("Napa", "500mg", "1+0+1", "5 days", null)));

        PrescriptionResponse response = service.issuePrescription(doctor, appointmentId, retryRequest);

        assertEquals(existingRxId, response.id());
        assertEquals("Updated diagnosis", response.diagnosisSummary());
    }
}
