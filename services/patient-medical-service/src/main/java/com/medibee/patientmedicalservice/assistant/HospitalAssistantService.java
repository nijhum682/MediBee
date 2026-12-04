package com.medibee.patientmedicalservice.assistant;

import com.medibee.patientmedicalservice.assistant.HospitalAssistant.AssistantReply;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

/**
 * Enforces clinical safety guardrails before delegating to the HospitalAssistant abstraction.
 */
@Service
public class HospitalAssistantService {

    private static final List<String> BLOCKED_KEYWORDS = List.of(
            "diagnose", "diagnosis", "prescribe", "prescription", "dosage", "dose",
            "medication", "medicine", "antibiotic", "symptom", "chest pain",
            "medical record", "patient record", "my history", "other patient");

    private final HospitalAssistant assistant;

    public HospitalAssistantService(HospitalAssistant assistant) {
        this.assistant = assistant;
    }

    public AssistantResponse ask(String question) {
        String trimmed = question == null ? "" : question.trim();
        if (containsRestrictedClinicalIntent(trimmed)) {
            return new AssistantResponse(
                    "I cannot provide medical diagnoses, prescribe medications, or access personal medical records. "
                            + "Please book an appointment with an approved MediBee doctor, or seek immediate emergency care if urgent.",
                    "GUARDRAIL",
                    HospitalAssistant.DISCLAIMER,
                    HospitalAssistant.DEFAULT_PROMPTS,
                    true);
        }

        AssistantReply reply = assistant.answer(trimmed);
        return new AssistantResponse(
                reply.answer(),
                reply.source(),
                HospitalAssistant.DISCLAIMER,
                HospitalAssistant.DEFAULT_PROMPTS,
                reply.clinicalBlocked());
    }

    public AssistantPromptsResponse getPrompts() {
        return new AssistantPromptsResponse(HospitalAssistant.DISCLAIMER, HospitalAssistant.DEFAULT_PROMPTS);
    }

    private boolean containsRestrictedClinicalIntent(String question) {
        String lower = question.toLowerCase(Locale.ROOT);
        return BLOCKED_KEYWORDS.stream().anyMatch(lower::contains);
    }
}
