package com.medibee.webapp.prescription;

import com.medibee.webapp.common.GatewayRestClientFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.HttpClientErrorException;

@Service
public class VisitCompletionFacade {

    public enum Result { COMPLETED, PRESCRIPTION_REQUIRED, RETRY }

    private final RestClient gateway;

    public VisitCompletionFacade(GatewayRestClientFactory factory) {
        this.gateway = factory.createAuthenticatedClient();
    }

    public Result complete(UUID appointmentId) {
        try {
            Map<?, ?> prescription = findRecord("/api/v1/medical/appointments/{id}/prescription", appointmentId);
            if (prescription == null) {
                return Result.PRESCRIPTION_REQUIRED;
            }
            Map<?, ?> consultation = findRecord("/api/v1/medical/appointments/{id}/consultation", appointmentId);
            if (consultation == null) {
                String advice = java.util.Objects.toString(prescription.get("generalInstructions"), "");
                consultation = savePrescriptionNotes(appointmentId, advice);
            }
            var completed = new LinkedHashMap<String, Object>();
            for (String field : List.of("chiefComplaint", "clinicalNotes", "assessment", "followUpInstructions")) {
                completed.put(field, consultation.get(field));
            }
            completed.put("visitStatus", "COMPLETED");

            // Queue completion can be retried if saving the clinical status fails afterward.
            gateway.post().uri("/api/v1/appointments/{id}/complete-visit", appointmentId)
                    .retrieve().toBodilessEntity();
            gateway.put().uri("/api/v1/medical/appointments/{id}/consultation", appointmentId)
                    .contentType(MediaType.APPLICATION_JSON).body(completed).retrieve().toBodilessEntity();
            return Result.COMPLETED;
        } catch (RestClientException ex) {
            return Result.RETRY;
        }
    }

    Map<String, Object> savePrescriptionNotes(UUID appointmentId, String advice) {
        Map<?, ?> existing = findRecord("/api/v1/medical/appointments/{id}/consultation", appointmentId);
        var notes = new LinkedHashMap<String, Object>();
        notes.put("chiefComplaint", existing == null ? "Not documented" : existing.get("chiefComplaint"));
        notes.put("clinicalNotes", existing == null ? "Prescription issued." : existing.get("clinicalNotes"));
        notes.put("assessment", existing == null ? null : existing.get("assessment"));
        notes.put("followUpInstructions", advice != null && !advice.isBlank()
                ? advice : existing == null ? null : existing.get("followUpInstructions"));
        notes.put("visitStatus", existing == null ? "IN_PROGRESS" : existing.get("visitStatus"));
        gateway.put().uri("/api/v1/medical/appointments/{id}/consultation", appointmentId)
                .contentType(MediaType.APPLICATION_JSON).body(notes).retrieve().toBodilessEntity();
        return notes;
    }

    private Map<?, ?> findRecord(String path, UUID appointmentId) {
        try {
            return gateway.get().uri(path, appointmentId).retrieve().body(Map.class);
        } catch (HttpClientErrorException.NotFound ex) {
            return null;
        }
    }
}
