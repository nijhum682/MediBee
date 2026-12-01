package com.medibee.patientmedicalservice.vitals;

import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.NotFoundException;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Business rules and authorization for recording and reading visit vital signs.
 */
@Service
public class VitalSignService {

    private final VitalSignRepository repository;
    private final ClinicalAuthorizationClient clinicalAuthClient;

    public VitalSignService(
            VitalSignRepository repository,
            ClinicalAuthorizationClient clinicalAuthClient) {
        this.repository = repository;
        this.clinicalAuthClient = clinicalAuthClient;
    }

    public VitalSignResponse recordVitals(
            AuthenticatedUser actor,
            UUID appointmentId,
            UpsertVitalSignRequest request) {
        if (!actor.isAssistant()) {
            throw new ForbiddenException("Only an assigned medical assistant can record vital signs");
        }
        if (request.diastolicBp() >= request.systolicBp()) {
            throw new BadRequestException("Diastolic BP must be lower than systolic BP");
        }

        AppointmentSummary appointment = clinicalAuthClient.verifyAppointment(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));

        if ("CANCELLED".equalsIgnoreCase(appointment.status()) || "REJECTED".equalsIgnoreCase(appointment.status())) {
            throw new BadRequestException("Cannot record vitals for a cancelled or declined appointment");
        }

        if (!clinicalAuthClient.isAssistantAssignedToDoctor(actor.userId(), appointment.doctorIdentityId())) {
            throw new ForbiddenException("Assistant is not assigned to the treating doctor for this visit");
        }

        Instant now = Instant.now();
        VitalSign vitalSign = repository.findByAppointmentId(appointmentId)
                .orElseGet(() -> {
                    VitalSign created = new VitalSign();
                    created.setId(UUID.randomUUID());
                    created.setAppointmentId(appointmentId);
                    created.setPatientIdentityId(appointment.patientIdentityId());
                    created.setDoctorIdentityId(appointment.doctorIdentityId());
                    created.setRecordedAt(now);
                    return created;
                });

        vitalSign.setRecordedByAssistantId(actor.userId());
        vitalSign.setSystolicBp(request.systolicBp());
        vitalSign.setDiastolicBp(request.diastolicBp());
        vitalSign.setPulseBpm(request.pulseBpm());
        vitalSign.setTemperatureCelsius(request.temperatureCelsius());
        vitalSign.setWeightKg(request.weightKg());
        if (request.symptoms() != null) {
            vitalSign.setSymptoms(request.symptoms().isBlank() ? null : request.symptoms().trim());
        }
        vitalSign.setNotes(request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
        vitalSign.setUpdatedAt(now);

        return VitalSignResponse.from(repository.save(vitalSign));
    }

    public VitalSignResponse getVitalsByAppointment(AuthenticatedUser actor, UUID appointmentId) {
        VitalSign vitalSign = repository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new NotFoundException("Vital signs not found for appointment: " + appointmentId));
        enforceReadAccess(actor, vitalSign);
        return VitalSignResponse.from(vitalSign);
    }

    public List<VitalSignResponse> getVitalsByPatient(AuthenticatedUser actor, UUID patientIdentityId) {
        if (actor.isPatient() && !actor.userId().equals(patientIdentityId)) {
            throw new ForbiddenException("Patients may only view their own vital signs");
        }
        if (!actor.isPatient() && !actor.isDoctor() && !actor.isAssistant() && !actor.isAdmin()) {
            throw new ForbiddenException("Access denied for role: " + actor.role());
        }
        return repository.findByPatientIdentityId(patientIdentityId).stream()
                .filter(v -> !actor.isDoctor() || actor.userId().equals(v.getDoctorIdentityId()))
                .filter(v -> !actor.isAssistant()
                        || clinicalAuthClient.isAssistantAssignedToDoctor(actor.userId(), v.getDoctorIdentityId()))
                .map(VitalSignResponse::from)
                .toList();
    }

    private void enforceReadAccess(AuthenticatedUser actor, VitalSign vitalSign) {
        if (actor.isAdmin()) {
            return;
        }
        if (actor.isPatient() && actor.userId().equals(vitalSign.getPatientIdentityId())) {
            return;
        }
        if (actor.isDoctor() && actor.userId().equals(vitalSign.getDoctorIdentityId())) {
            return;
        }
        if (actor.isAssistant()
                && clinicalAuthClient.isAssistantAssignedToDoctor(actor.userId(), vitalSign.getDoctorIdentityId())) {
            return;
        }
        throw new ForbiddenException("You are not authorized to view vital signs for this visit");
    }
}
