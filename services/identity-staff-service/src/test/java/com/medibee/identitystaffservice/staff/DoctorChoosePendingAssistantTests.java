package com.medibee.identitystaffservice.staff;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class DoctorChoosePendingAssistantTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void doctorCanListAndChooseUnassignedPendingAssistant() throws Exception {
        String doctorToken = login("doctor@medibee.local", "MediBee123!");
        String assistantToken = login("assistant@medibee.local", "MediBee123!");

        UUID pendingAssistantId = UUID.nameUUIDFromBytes("pending.assistant@medibee.local".getBytes());

        // Assistant cannot access doctor pending-assistants endpoint
        mvc.perform(get("/api/v1/identity/staff/me/pending-assistants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assistantToken))
                .andExpect(status().isForbidden());

        // Doctor sees unassigned pending assistant
        mvc.perform(get("/api/v1/identity/staff/me/pending-assistants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(pendingAssistantId.toString())));

        // Doctor chooses the pending assistant
        mvc.perform(post("/api/v1/identity/staff/me/choose-assistant/{assistantId}", pendingAssistantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantId").value(pendingAssistantId.toString()))
                .andExpect(jsonPath("$.assistantStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.active").value(true));

        // Chosen assistant is no longer in pending-assistants and can now log in
        mvc.perform(get("/api/v1/identity/staff/me/pending-assistants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(pendingAssistantId.toString()))));

        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pending.assistant@medibee.local\",\"password\":\"MediBee123!\"}"))
                .andExpect(status().isOk());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
