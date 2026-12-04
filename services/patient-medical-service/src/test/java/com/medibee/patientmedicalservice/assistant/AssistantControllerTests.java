package com.medibee.patientmedicalservice.assistant;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AssistantControllerTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void returnsSuggestedPromptsAndDisclaimer() throws Exception {
        mvc.perform(get("/api/v1/medical/assistant/prompts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disclaimer", containsString("General hospital information only")))
                .andExpect(jsonPath("$.suggestedPrompts", hasSize(4)));
    }

    @Test
    void answersHospitalFaqQuestions() throws Exception {
        mvc.perform(post("/api/v1/medical/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"Where is MediBee Hospital located and when is it open?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockedClinicalRequest").value(false))
                .andExpect(jsonPath("$.source").value("FAQ_FALLBACK"))
                .andExpect(jsonPath("$.answer", containsString("Fulbarigate, Khulna")));
    }

    @Test
    void blocksDiagnosisRequestWithGuardrail() throws Exception {
        mvc.perform(post("/api/v1/medical/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"Please give me a diagnosis and prescription for headache\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockedClinicalRequest").value(true))
                .andExpect(jsonPath("$.source").value("GUARDRAIL"));
    }

    @Test
    void rejectsBlankQuestion() throws Exception {
        mvc.perform(post("/api/v1/medical/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.question").exists());
    }
}
