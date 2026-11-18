package com.medibee.patientmedicalservice.assistant;

import java.util.List;

public record AssistantPromptsResponse(
        String disclaimer,
        List<String> suggestedPrompts
) {
}
