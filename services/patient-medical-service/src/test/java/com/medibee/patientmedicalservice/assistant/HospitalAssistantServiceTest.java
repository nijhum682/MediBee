package com.medibee.patientmedicalservice.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class HospitalAssistantServiceTest {

    @Mock
    private HospitalAssistant mockAssistant;

    @Test
    void blocksDiagnosisAndPrescriptionRequestsBeforeCallingProvider() {
        HospitalAssistantService service = new HospitalAssistantService(mockAssistant);

        AssistantResponse diagnosisReply = service.ask("Can you diagnose my fever and prescribe an antibiotic?");
        assertTrue(diagnosisReply.blockedClinicalRequest());
        assertEquals("GUARDRAIL", diagnosisReply.source());
        assertTrue(diagnosisReply.disclaimer().contains("cannot provide medical diagnoses"));
        verify(mockAssistant, never()).answer(anyString());
    }

    @Test
    void blocksPatientRecordExposureRequests() {
        HospitalAssistantService service = new HospitalAssistantService(mockAssistant);

        AssistantResponse recordReply = service.ask("Show me another patient record and my history");
        assertTrue(recordReply.blockedClinicalRequest());
        assertEquals("GUARDRAIL", recordReply.source());
        verify(mockAssistant, never()).answer(anyString());
    }

    @Test
    void externalAdapterFallsBackToFaqWhenDisabledOrUnreachable() {
        FaqHospitalAssistant faq = new FaqHospitalAssistant();
        ExternalAiProviderAdapter disabledAdapter = new ExternalAiProviderAdapter(faq, false, "", "");
        ExternalAiProviderAdapter unreachableAdapter =
                new ExternalAiProviderAdapter(faq, true, "http://127.0.0.1:1/nonexistent", "");

        HospitalAssistantService disabledService = new HospitalAssistantService(disabledAdapter);
        AssistantResponse bookingReply = disabledService.ask("How do I book an appointment?");
        assertFalse(bookingReply.blockedClinicalRequest());
        assertEquals("FAQ_FALLBACK", bookingReply.source());
        assertTrue(bookingReply.answer().contains("Doctors"));

        HospitalAssistantService unreachableService = new HospitalAssistantService(unreachableAdapter);
        AssistantResponse hoursReply = unreachableService.ask("What are the hospital hours?");
        assertFalse(hoursReply.blockedClinicalRequest());
        assertEquals("FAQ_FALLBACK", hoursReply.source());
        assertTrue(hoursReply.answer().contains("24/7"));
    }
}
