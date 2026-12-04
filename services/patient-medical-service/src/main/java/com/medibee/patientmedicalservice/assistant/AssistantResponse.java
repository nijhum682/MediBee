package com.medibee.patientmedicalservice.assistant;

import java.util.List;

public record AssistantResponse(
        String answer,
        String source,
        String disclaimer,
        List<String> suggestedPrompts,
        boolean blockedClinicalRequest
) {
}
