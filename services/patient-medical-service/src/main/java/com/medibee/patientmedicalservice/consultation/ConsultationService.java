package com.medibee.patientmedicalservice.consultation;

import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.NotFoundException;
import com.medibee.patientmedicalservice.prescription.Prescription;
import com.medibee.patientmedicalservice.prescription.PrescriptionRepository;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Business rules and authorization for consultation records and patient medical history.
 */
@Service
public class ConsultationService {

    private final ConsultationRepository repository;
    private final ClinicalAuthorizationClient clinicalAuthClient;
    private final PrescriptionRepository prescriptionRepository;

    public ConsultationService(
            ConsultationRepository repository,
            ClinicalAuthorizationClient clinicalAuthClient) {
        this(repository, clinicalAuthClient, null);
    }

    @Autowired
    public ConsultationService(
            ConsultationRepository repository,
            ClinicalAuthorizationClient clinicalAuthClient,
            PrescriptionRepository prescriptionRepository) {
        this.repository = repository;
        this.clinicalAuthClient = clinicalAuthClient;
        this.prescriptionRepository = prescriptionRepository;
    }

    public ConsultationResponse upsertConsultation(
            AuthenticatedUser actor,
            UUID appointmentId,
            UpsertConsultationRequest request) {
        if (!actor.isDoctor()) {
            throw new ForbiddenException("Only the treating doctor can record consultation notes");
        }

        AppointmentSummary appointment = clinicalAuthClient.verifyAppointment(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));

        if ("CANCELLED".equalsIgnoreCase(appointment.status()) || "REJECTED".equalsIgnoreCase(appointment.status())) {
            throw new BadRequestException("Cannot record consultation for a cancelled or declined appointment");
        }

        if (!actor.userId().equals(appointment.doctorIdentityId())) {
            throw new ForbiddenException("Only the treating doctor for this appointment can write consultation notes");
        }

        Instant now = Instant.now();
        ConsultationRecord record = repository.findByAppointmentId(appointmentId)
                .orElseGet(() -> {
                    ConsultationRecord created = new ConsultationRecord();
                    created.setId(UUID.randomUUID());
                    created.setAppointmentId(appointmentId);
                    created.setPatientIdentityId(appointment.patientIdentityId());
                    created.setDoctorIdentityId(appointment.doctorIdentityId());
                    created.setCreatedAt(now);
                    return created;
                });

        record.setChiefComplaint(request.chiefComplaint().trim());
        record.setClinicalNotes(request.clinicalNotes().trim());
        record.setAssessment(normalizeBlankToNull(request.assessment()));
        record.setFollowUpInstructions(normalizeBlankToNull(request.followUpInstructions()));
        record.setVisitStatus(request.visitStatus() == null || request.visitStatus().isBlank()
                ? "COMPLETED"
                : request.visitStatus().trim().toUpperCase());
        record.setUpdatedAt(now);

        return ConsultationResponse.from(repository.save(record));
    }

    public ConsultationResponse getConsultationByAppointment(AuthenticatedUser actor, UUID appointmentId) {
        ConsultationRecord record = repository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new NotFoundException("Consultation record not found for appointment: " + appointmentId));
        enforceReadAccess(actor, record);
        return ConsultationResponse.from(record);
    }

    public List<ConsultationResponse> getConsultationsByPatient(AuthenticatedUser actor, UUID patientIdentityId) {
        if (actor.isPatient() && !actor.userId().equals(patientIdentityId)) {
            throw new ForbiddenException("Patients may only access their own consultation history");
        }
        if (!actor.isPatient() && !actor.isDoctor() && !actor.isAdmin()) {
            throw new ForbiddenException("Access denied for role: " + actor.role());
        }
        return repository.findByPatientIdentityId(patientIdentityId).stream()
                .filter(c -> !actor.isDoctor() || actor.userId().equals(c.getDoctorIdentityId()))
                .map(ConsultationResponse::from)
                .toList();
    }

    public List<DoctorVisitHistoryResponse> getDoctorCompletedVisits(AuthenticatedUser actor) {
        if (!actor.isDoctor()) {
            throw new ForbiddenException("Only doctors may view their completed visit history");
        }
        return repository.findByDoctorIdentityId(actor.userId()).stream()
                .filter(c -> "COMPLETED".equalsIgnoreCase(c.getVisitStatus()))
                .map(c -> {
                    UUID prescriptionId = prescriptionRepository == null
                            ? null
                            : prescriptionRepository.findByAppointmentId(c.getAppointmentId())
                                    .map(Prescription::getId)
                                    .orElse(null);
                    return new DoctorVisitHistoryResponse(
                            c.getId(),
                            c.getAppointmentId(),
                            c.getPatientIdentityId(),
                            c.getDoctorIdentityId(),
                            c.getChiefComplaint(),
                            c.getAssessment(),
                            c.getVisitStatus(),
                            prescriptionId,
                            c.getUpdatedAt());
                })
                .toList();
    }

    private void enforceReadAccess(AuthenticatedUser actor, ConsultationRecord record) {
        if (actor.isAdmin()) {
            return;
        }
        if (actor.isPatient() && actor.userId().equals(record.getPatientIdentityId())) {
            return;
        }
        if (actor.isDoctor() && actor.userId().equals(record.getDoctorIdentityId())) {
            return;
        }
        throw new ForbiddenException("You are not authorized to access this consultation record");
    }

    private String normalizeBlankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
