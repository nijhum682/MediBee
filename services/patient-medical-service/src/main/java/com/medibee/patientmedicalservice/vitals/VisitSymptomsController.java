package com.medibee.patientmedicalservice.vitals;

import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient;
import com.medibee.patientmedicalservice.identity.ClinicalAuthorizationClient.AppointmentSummary;
import com.medibee.patientmedicalservice.identity.IdentityVerificationClient;
import com.medibee.patientmedicalservice.patient.PatientProfile;
import com.medibee.patientmedicalservice.patient.PatientProfileRepository;
import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/medical/appointments/{id}/symptoms")
public class VisitSymptomsController {
    private final ClinicalAuthorizationClient clinical;
    private final RequestIdentityResolver identities;
    private final PatientProfileRepository profiles;
    private final IdentityVerificationClient patientIdentities;
    private final ObjectProvider<JdbcTemplate> database;
    private final Map<UUID, String> localNotes = new ConcurrentHashMap<>();

    public VisitSymptomsController(ClinicalAuthorizationClient clinical, RequestIdentityResolver identities,
            ObjectProvider<JdbcTemplate> database, PatientProfileRepository profiles,
            IdentityVerificationClient patientIdentities) {
        this.clinical = clinical;
        this.identities = identities;
        this.database = database;
        this.profiles = profiles;
        this.patientIdentities = patientIdentities;
    }

    public record Symptoms(@NotBlank @Size(max = 1000) String notes) {}

    @GetMapping
    public Symptoms read(HttpServletRequest request, @PathVariable UUID id) {
        authorize(request, id, false);
        JdbcTemplate jdbc = database.getIfAvailable();
        if (jdbc == null) return new Symptoms(localNotes.getOrDefault(id, ""));
        return jdbc.query("SELECT notes FROM visit_symptoms WHERE appointment_id = ?",
                (row, index) -> new Symptoms(row.getString(1)), id).stream().findFirst().orElse(new Symptoms(""));
    }

    public record PatientName(String fullName) {}

    @GetMapping("/patient-name")
    public PatientName patientName(HttpServletRequest request, @PathVariable UUID id) {
        UUID patientId = authorize(request, id, false).patientIdentityId();
        String fullName = profiles.findByIdentityUserId(patientId)
                .map(PatientProfile::getFullName)
                .filter(name -> !name.isBlank())
                .or(() -> patientIdentities.fetchPatientIdentity(patientId)
                        .map(IdentityVerificationClient.IdentityUserSummary::fullName))
                .orElse(null);
        return new PatientName(fullName);
    }

    @PutMapping
    public Symptoms write(HttpServletRequest request, @PathVariable UUID id, @Valid @RequestBody Symptoms symptoms) {
        authorize(request, id, true);
        String notes = symptoms.notes().strip();
        JdbcTemplate jdbc = database.getIfAvailable();
        if (jdbc == null) {
            localNotes.put(id, notes);
        } else {
            jdbc.update("""
                    INSERT INTO visit_symptoms (appointment_id, notes) VALUES (?, ?)
                    ON CONFLICT (appointment_id) DO UPDATE SET notes = EXCLUDED.notes
                    """, id, notes);
        }
        return new Symptoms(notes);
    }

    private AppointmentSummary authorize(HttpServletRequest request, UUID id, boolean writing) {
        var user = identities.resolve(request);
        var appointment = clinical.verifyAppointment(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        boolean assigned = user.isAssistant()
                && clinical.isAssistantAssignedToDoctor(user.userId(), appointment.doctorIdentityId());
        boolean treatingDoctor = user.isDoctor() && user.userId().equals(appointment.doctorIdentityId());
        if (!assigned && (writing || !treatingDoctor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (writing && !java.util.List.of("ACCEPTED", "CHECKED_IN", "IN_QUEUE").contains(appointment.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Visit must be approved and open");
        }
        return appointment;
    }
}
