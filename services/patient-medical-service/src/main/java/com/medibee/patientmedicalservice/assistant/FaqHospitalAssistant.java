package com.medibee.patientmedicalservice.assistant;

import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Deterministic, reliable FAQ fallback implementing HospitalAssistant.
 */
@Component("faqHospitalAssistant")
public class FaqHospitalAssistant implements HospitalAssistant {

    @Override
    public AssistantReply answer(String question) {
        String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT);

        if (normalized.contains("book") || normalized.contains("appointment") || normalized.contains("slot")) {
            return new AssistantReply(
                    "To book an appointment: 1) Browse approved doctors on the Doctors page, "
                            + "2) Register or sign in with your patient account, and "
                            + "3) Select an available date and time slot.",
                    "FAQ_FALLBACK",
                    false);
        }
        if (normalized.contains("doctor") || normalized.contains("department") || normalized.contains("specialist")) {
            return new AssistantReply(
                    "You can view all approved, active doctors and their schedules on the public Doctors directory (/doctors) without logging in.",
                    "FAQ_FALLBACK",
                    false);
        }
        if (normalized.contains("queue") || normalized.contains("serial") || normalized.contains("check-in") || normalized.contains("check in")) {
            return new AssistantReply(
                    "When you arrive at MediBee Hospital, the assigned medical assistant checks in your appointment and assigns your serial number. You can track your live queue status from your patient portal.",
                    "FAQ_FALLBACK",
                    false);
        }
        if (normalized.contains("hour") || normalized.contains("open") || normalized.contains("time")
                || normalized.contains("location") || normalized.contains("address") || normalized.contains("contact") || normalized.contains("phone")) {
            return new AssistantReply(
                    "MediBee Hospital, Khulna (Fulbarigate, Khulna) is open 24/7. "
                            + "You can reach us at +880 1641-930120 or medibee@gmail.com.",
                    "FAQ_FALLBACK",
                    false);
        }

        return new AssistantReply(
                "Welcome to MediBee Hospital, Khulna (open 24/7 at Fulbarigate, Khulna). "
                        + "I can help with hospital hours, contact details, finding approved doctors, and booking or check-in guidance.",
                "FAQ_FALLBACK",
                false);
    }
}
