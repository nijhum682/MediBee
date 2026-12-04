package com.medibee.patientmedicalservice.vitals;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import java.util.UUID;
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
        "medibee.security.allow-header-identity=true",
        "medibee.clinical.verify-remote=false"
})
class VitalSignControllerTests {

    private static final UUID DEMO_DOCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mvc;

    @Test
    void assistantRecordsVitalsAndTreatingDoctorCanReadThem() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        UUID assistantId = UUID.randomUUID();

        String payload = """
                {
                  "systolicBp": 122,
                  "diastolicBp": 82,
                  "pulseBpm": 74,
                  "temperatureCelsius": 36.9,
                  "weightKg": 68.5,
                  "notes": "Normal resting vitals"
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/vitals")
                        .header(RequestIdentityResolver.HEADER_USER_ID, assistantId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "ASSISTANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloodPressureDisplay").value("122/82 mmHg"))
                .andExpect(jsonPath("$.pulseBpm").value(74));

        mvc.perform(get("/api/v1/medical/appointments/" + appointmentId + "/vitals")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloodPressureDisplay").value("122/82 mmHg"))
                .andExpect(jsonPath("$.weightKg").value(68.5));
    }

    @Test
    void rejectsOutOfRangeVitalUnits() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        UUID assistantId = UUID.randomUUID();

        String invalidPayload = """
                {
                  "systolicBp": 350,
                  "diastolicBp": 10,
                  "pulseBpm": 5,
                  "temperatureCelsius": 50.0,
                  "weightKg": 0.1
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/vitals")
                        .header(RequestIdentityResolver.HEADER_USER_ID, assistantId.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "ASSISTANT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.systolicBp").exists())
                .andExpect(jsonPath("$.validationErrors.diastolicBp").exists())
                .andExpect(jsonPath("$.validationErrors.pulseBpm").exists());
    }

    @Test
    void patientCannotWriteVitals() throws Exception {
        String payload = """
                {
                  "systolicBp": 120,
                  "diastolicBp": 80,
                  "pulseBpm": 72,
                  "temperatureCelsius": 36.8,
                  "weightKg": 65.0
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + UUID.randomUUID() + "/vitals")
                        .header(RequestIdentityResolver.HEADER_USER_ID, UUID.randomUUID().toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }
}
