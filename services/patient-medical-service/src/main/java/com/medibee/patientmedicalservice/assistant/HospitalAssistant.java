package com.medibee.patientmedicalservice.assistant;

import java.util.List;

/**
 * Common abstraction for hospital FAQ and appointment guidance (Dependency Inversion Principle).
 */
public interface HospitalAssistant {

    String DISCLAIMER = "General hospital information only. MediBee Assistant cannot provide "
            + "medical diagnoses, prescriptions, or access personal medical records.";

    List<String> DEFAULT_PROMPTS = List.of(
            "How do I book an appointment?",
            "What are the hospital hours and location?",
            "How can I find an approved doctor?",
            "How does check-in and serial queue work?");

    AssistantReply answer(String question);

    record AssistantReply(String answer, String source, boolean clinicalBlocked) {
    }
}
