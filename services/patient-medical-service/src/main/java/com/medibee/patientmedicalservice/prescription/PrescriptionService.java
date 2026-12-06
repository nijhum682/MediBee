package com.medibee.patientmedicalservice.prescription;

import com.medibee.patientmedicalservice.consultation.ConsultationRecord;
import com.medibee.patientmedicalservice.consultation.ConsultationRepository;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.DoctorProfileSummary;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.BadRequestException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.ForbiddenException;
import com.medibee.patientmedicalservice.patient.MedicalExceptions.NotFoundException;
import com.medibee.patientmedicalservice.patient.PatientProfile;
import com.medibee.patientmedicalservice.patient.PatientProfileRepository;
import com.medibee.patientmedicalservice.prescription.IssuePrescriptionRequest.PrescriptionItemRequest;
import com.medibee.patientmedicalservice.security.AuthenticatedUser;
import com.medibee.patientmedicalservice.vitals.VitalSign;
import com.medibee.patientmedicalservice.vitals.VitalSignRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Business rules, role enforcement, dynamic context enrichment, and PDF rendering for e-prescriptions.
 */
@Service
public class PrescriptionService {

    private final PrescriptionRepository repository;
    private final ClinicalAuthorizationClient clinicalAuthClient;
    private final PatientProfileRepository patientProfileRepository;
    private final ConsultationRepository consultationRepository;
    private final VitalSignRepository vitalSignRepository;
    private final PrescriptionPdfRenderer pdfRenderer;

    public PrescriptionService(
            PrescriptionRepository repository,
            ClinicalAuthorizationClient clinicalAuthClient,
            PatientProfileRepository patientProfileRepository,
            ConsultationRepository consultationRepository,
            VitalSignRepository vitalSignRepository,
            PrescriptionPdfRenderer pdfRenderer) {
        this.repository = repository;
        this.clinicalAuthClient = clinicalAuthClient;
        this.patientProfileRepository = patientProfileRepository;
        this.consultationRepository = consultationRepository;
        this.vitalSignRepository = vitalSignRepository;
        this.pdfRenderer = pdfRenderer;
    }

    public PrescriptionResponse issuePrescription(
            AuthenticatedUser actor,
            UUID appointmentId,
            IssuePrescriptionRequest request) {
        if (!actor.isDoctor()) {
            throw new ForbiddenException("Only a doctor can issue an electronic prescription");
        }

        AppointmentSummary appointment = clinicalAuthClient.verifyAppointment(appointmentId)
                .orElseThrow(() -> new NotFoundException("Appointment not found: " + appointmentId));

        if ("CANCELLED".equalsIgnoreCase(appointment.status()) || "REJECTED".equalsIgnoreCase(appointment.status())) {
            throw new BadRequestException("Cannot issue a prescription for a cancelled or declined appointment");
        }

        if (!actor.userId().equals(appointment.doctorIdentityId())) {
            throw new ForbiddenException("Only the treating doctor for this appointment can issue a prescription");
        }

        Instant now = Instant.now();
        Prescription prescription = repository.findByAppointmentId(appointmentId)
                .orElseGet(() -> {
                    Prescription created = new Prescription();
                    created.setId(UUID.randomUUID());
                    created.setAppointmentId(appointmentId);
                    created.setPatientIdentityId(appointment.patientIdentityId());
                    created.setDoctorIdentityId(appointment.doctorIdentityId());
                    created.setIssuedAt(now);
                    return created;
                });

        prescription.setDiagnosisSummary(normalizeBlankToNull(request.diagnosisSummary()));
        prescription.setInvestigations(normalizeBlankToNull(request.investigations()));
        prescription.setFollowUp(normalizeBlankToNull(request.followUp()));
        prescription.setGeneralInstructions(normalizeBlankToNull(request.generalInstructions()));
        prescription.setUpdatedAt(now);

        List<PrescriptionItem> items = new ArrayList<>();
        int index = 0;
        for (PrescriptionItemRequest itemReq : request.items()) {
            items.add(new PrescriptionItem(
                    UUID.randomUUID(),
                    itemReq.medicineName().trim(),
                    itemReq.dosage().trim(),
                    itemReq.frequency().trim(),
                    itemReq.duration().trim(),
                    normalizeBlankToNull(itemReq.instructions()),
                    index++));
        }
        prescription.setItems(items);

        return enrichResponse(repository.save(prescription));
    }

    public PrescriptionResponse getPrescriptionById(AuthenticatedUser actor, UUID prescriptionId) {
        Prescription prescription = repository.findById(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found: " + prescriptionId));
        enforceReadAccess(actor, prescription);
        return enrichResponse(prescription);
    }

    public PrescriptionResponse getPrescriptionByAppointment(AuthenticatedUser actor, UUID appointmentId) {
        Prescription prescription = repository.findByAppointmentId(appointmentId)
                .orElseThrow(() -> new NotFoundException("Prescription not found for appointment: " + appointmentId));
        enforceReadAccess(actor, prescription);
        return enrichResponse(prescription);
    }

    public List<PrescriptionResponse> getPrescriptionsByPatient(AuthenticatedUser actor, UUID patientIdentityId) {
        if (actor.isPatient() && !actor.userId().equals(patientIdentityId)) {
            throw new ForbiddenException("Patients may only view their own prescriptions");
        }
        if (!actor.isPatient() && !actor.isDoctor() && !actor.isAdmin()) {
            throw new ForbiddenException("Access denied for role: " + actor.role());
        }
        return repository.findByPatientIdentityId(patientIdentityId).stream()
                .filter(p -> !actor.isDoctor() || actor.userId().equals(p.getDoctorIdentityId()))
                .map(this::enrichResponse)
                .toList();
    }

    public byte[] renderPrescriptionPdf(AuthenticatedUser actor, UUID prescriptionId) {
        Prescription prescription = repository.findById(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found: " + prescriptionId));
        enforceReadAccess(actor, prescription);
        return pdfRenderer.render(enrichResponse(prescription));
    }

    private PrescriptionResponse enrichResponse(Prescription p) {
        Optional<DoctorProfileSummary> doctorOpt = clinicalAuthClient.fetchDoctorProfile(p.getDoctorIdentityId());
        Optional<PatientProfile> patientOpt = patientProfileRepository.findByIdentityUserId(p.getPatientIdentityId());
        Optional<ConsultationRecord> consultationOpt = consultationRepository.findByAppointmentId(p.getAppointmentId());
        Optional<VitalSign> vitalOpt = vitalSignRepository.findByAppointmentId(p.getAppointmentId());

        String doctorName = doctorOpt.map(DoctorProfileSummary::fullName).orElse(null);
        String doctorQualifications = doctorOpt.map(DoctorProfileSummary::qualifications).orElse(null);
        String doctorDepartment = doctorOpt.map(DoctorProfileSummary::department).orElse(null);
        String doctorBmdc = doctorOpt.map(DoctorProfileSummary::bmdcNumber).orElse(null);

        String patientName = patientOpt.map(PatientProfile::getFullName).orElse(null);
        String patientGender = patientOpt.map(PatientProfile::getGender).orElse(null);
        String patientAge = patientOpt.map(PatientProfile::getDateOfBirth)
                .map(this::formatAge)
                .orElse(null);
        String patientWeight = vitalOpt.map(v -> v.getWeightKg() + " kg").orElse(null);

        List<String> chiefComplaints = consultationOpt
                .map(ConsultationRecord::getChiefComplaint)
                .map(String::trim)
                .filter(text -> !text.isBlank() && !"Not documented".equalsIgnoreCase(text))
                .map(PrescriptionResponse::splitLines)
                .filter(list -> !list.isEmpty())
                .or(() -> vitalOpt.map(VitalSign::getSymptoms).map(PrescriptionResponse::splitLines))
                .orElse(List.of());

        return PrescriptionResponse.from(
                p,
                doctorName,
                doctorQualifications,
                doctorDepartment,
                doctorBmdc,
                patientName,
                patientGender,
                patientAge,
                patientWeight,
                chiefComplaints);
    }

    private String formatAge(LocalDate dob) {
        Period period = Period.between(dob, LocalDate.now());
        if (period.getYears() <= 0) {
            return period.getMonths() + "m";
        }
        return period.getMonths() > 0
                ? period.getYears() + "y " + period.getMonths() + "m"
                : period.getYears() + "y";
    }

    private void enforceReadAccess(AuthenticatedUser actor, Prescription prescription) {
        if (actor.isAdmin()) {
            return;
        }
        if (actor.isPatient() && actor.userId().equals(prescription.getPatientIdentityId())) {
            return;
        }
        if (actor.isDoctor() && actor.userId().equals(prescription.getDoctorIdentityId())) {
            return;
        }
        throw new ForbiddenException("You are not authorized to access this prescription");
    }

    private String normalizeBlankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
