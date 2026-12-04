package com.medibee.patientmedicalservice.patient;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "medibee.security.jwt-secret=test-secret-key-for-medibee-unit-tests-2026",
        "medibee.security.allow-header-identity=true",
        "medibee.identity.verify-remote=false"
})
class PatientProfileControllerTests {

    private static final String TEST_SECRET = "test-secret-key-for-medibee-unit-tests-2026";

    @Autowired
    private MockMvc mvc;

    @Test
    void rejectsUnauthenticatedRequests() throws Exception {
        mvc.perform(get("/api/v1/medical/patients/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void patientCanCreateUpdateAndReadOwnProfile() throws Exception {
        UUID patientId = UUID.randomUUID();
        String payload = """
                {
                  "fullName": "Amina Rahman",
                  "dateOfBirth": "1996-05-14",
                  "gender": "FEMALE",
                  "bloodGroup": "O+",
                  "phone": "+8801711000001",
                  "address": "Khulna, Bangladesh",
                  "emergencyContactName": "Karim Rahman",
                  "emergencyContactPhone": "+8801711000002",
                  "allergies": "Penicillin",
                  "chronicConditions": "None"
                }
                """;

        mvc.perform(put("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, patientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identityUserId").value(patientId.toString()))
                .andExpect(jsonPath("$.fullName").value("Amina Rahman"))
                .andExpect(jsonPath("$.bloodGroup").value("O+"));

        mvc.perform(get("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, patientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Amina Rahman"))
                .andExpect(jsonPath("$.allergies").value("Penicillin"));

        mvc.perform(get("/api/v1/medical/patients/" + patientId)
                        .header(RequestIdentityResolver.HEADER_USER_ID, patientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identityUserId").value(patientId.toString()));

        mvc.perform(get("/api/v1/medical/patients/me/history")
                        .header(RequestIdentityResolver.HEADER_USER_ID, patientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.fullName").value("Amina Rahman"))
                .andExpect(jsonPath("$.visits", hasSize(0)))
                .andExpect(jsonPath("$.prescriptions", hasSize(0)));
    }

    @Test
    void patientCannotAccessAnotherPatientsProfile() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherPatientId = UUID.randomUUID();

        String payload = """
                {
                  "fullName": "Owner Patient",
                  "gender": "MALE",
                  "bloodGroup": "A+"
                }
                """;

        mvc.perform(put("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, ownerId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/medical/patients/" + ownerId)
                        .header(RequestIdentityResolver.HEADER_USER_ID, otherPatientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void nonPatientCannotUpsertOwnPatientProfile() throws Exception {
        UUID doctorId = UUID.randomUUID();
        String payload = """
                {
                  "fullName": "Dr. Test"
                }
                """;

        mvc.perform(put("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, doctorId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidProfileInput() throws Exception {
        UUID patientId = UUID.randomUUID();
        String invalidPayload = """
                {
                  "fullName": "",
                  "dateOfBirth": "2099-01-01",
                  "bloodGroup": "INVALID"
                }
                """;

        mvc.perform(put("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, patientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.fullName").exists())
                .andExpect(jsonPath("$.validationErrors.dateOfBirth").exists())
                .andExpect(jsonPath("$.validationErrors.bloodGroup").exists());
    }

    @Test
    void acceptsValidSignedJwtBearerToken() throws Exception {
        UUID patientId = UUID.randomUUID();
        String jwt = signJwt(patientId, "PATIENT", Instant.now().plusSeconds(300).getEpochSecond());

        String payload = """
                {
                  "fullName": "JWT Patient",
                  "bloodGroup": "B+"
                }
                """;

        mvc.perform(put("/api/v1/medical/patients/me")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("JWT Patient"));

        assertValidHistoryWithEmptyLists(jwt);
    }

    @Test
    void autoInitializesProfileOnFirstDashboardVisit() throws Exception {
        UUID newPatientId = UUID.randomUUID();

        mvc.perform(get("/api/v1/medical/patients/me")
                        .header(RequestIdentityResolver.HEADER_USER_ID, newPatientId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identityUserId").value(newPatientId.toString()))
                .andExpect(jsonPath("$.fullName").value("MediBee Patient"));
    }

    private void assertValidHistoryWithEmptyLists(String jwt) throws Exception {
        mvc.perform(get("/api/v1/medical/patients/me/history")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visits", hasSize(0)))
                .andExpect(jsonPath("$.prescriptions", hasSize(0)));
    }

    private String signJwt(UUID subject, String role, long exp) throws Exception {
        String headerJson = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String payloadJson = String.format(
                "{\"sub\":\"%s\",\"role\":\"%s\",\"exp\":%d}", subject, role, exp);
        String headerB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
        String payloadB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sig = mac.doFinal((headerB64 + "." + payloadB64).getBytes(StandardCharsets.UTF_8));
        String sigB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        return headerB64 + "." + payloadB64 + "." + sigB64;
    }
}
