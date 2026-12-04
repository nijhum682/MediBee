package com.medibee.identitystaffservice.auth;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthAndRbacTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void activeAccountsLoginAndReceiveJwt() throws Exception {
        for (String[] pair : new String[][]{
            {"patient@medibee.local", "PATIENT"},
            {"doctor@medibee.local", "DOCTOR"},
            {"assistant@medibee.local", "ASSISTANT"},
            {"admin@medibee.local", "ADMIN"}
        }) {
            mvc.perform(post("/api/v1/identity/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + pair[0] + "\",\"password\":\"MediBee123!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value(notNullValue()))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.account.role").value(pair[1]))
                    .andExpect(jsonPath("$.account.status").value("ACTIVE"));
        }
    }

    @Test
    void wrongCredentialsFailWithUnauthorized() throws Exception {
        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"patient@medibee.local\",\"password\":\"WrongPass!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"missing@medibee.local\",\"password\":\"MediBee123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void pendingAndSuspendedStaffAreBlocked() throws Exception {
        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pending@medibee.local\",\"password\":\"MediBee123!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING"));

        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"suspended@medibee.local\",\"password\":\"MediBee123!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void protectedEndpointsRejectUnauthenticatedAndInvalidTokens() throws Exception {
        mvc.perform(get("/api/v1/identity/auth/me"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/v1/identity/admin/overview")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointsEnforceRolePermissions() throws Exception {
        String patientToken = loginAndGetToken("patient@medibee.local", "MediBee123!");
        String doctorToken = loginAndGetToken("doctor@medibee.local", "MediBee123!");
        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        mvc.perform(get("/api/v1/identity/patient/me/summary")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("PATIENT"));

        mvc.perform(get("/api/v1/identity/admin/overview")
                        .header("Authorization", "Bearer " + patientToken))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/v1/identity/staff/me/summary")
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("DOCTOR"));

        mvc.perform(get("/api/v1/identity/admin/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scope").value("ADMIN"));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
