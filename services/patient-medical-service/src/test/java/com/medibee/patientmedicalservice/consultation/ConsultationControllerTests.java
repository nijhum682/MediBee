package com.medibee.patientmedicalservice.consultation;

import static org.hamcrest.Matchers.hasSize;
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
class ConsultationControllerTests {

    private static final UUID DEMO_PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID DEMO_DOCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mvc;

    @Test
    void treatingDoctorRecordsConsultationAndPatientReadsOwnHistory() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        String payload = """
                {
                  "chiefComplaint": "Seasonal fever",
                  "clinicalNotes": "Temperature 37.8 C, mild fatigue",
                  "assessment": "Suspected viral fever",
                  "followUpInstructions": "Hydrate and follow up in 3 days",
                  "visitStatus": "COMPLETED"
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/consultation")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chiefComplaint").value("Seasonal fever"))
                .andExpect(jsonPath("$.visitStatus").value("COMPLETED"));

        mvc.perform(get("/api/v1/medical/appointments/" + appointmentId + "/consultation")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_PATIENT_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessment").value("Suspected viral fever"));

        mvc.perform(get("/api/v1/medical/patients/" + DEMO_PATIENT_ID + "/consultations")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_PATIENT_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].chiefComplaint").value("Seasonal fever"));
    }

    @Test
    void blocksAnotherPatientFromReadingConsultation() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        String payload = """
                {
                  "chiefComplaint": "Migraine",
                  "clinicalNotes": "Observed photophobia"
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/consultation")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/medical/appointments/" + appointmentId + "/consultation")
                        .header(RequestIdentityResolver.HEADER_USER_ID, UUID.randomUUID().toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsBlankChiefComplaintOrNotes() throws Exception {
        mvc.perform(put("/api/v1/medical/appointments/" + UUID.randomUUID() + "/consultation")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chiefComplaint\": \"\", \"clinicalNotes\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.chiefComplaint").exists())
                .andExpect(jsonPath("$.validationErrors.clinicalNotes").exists());
    }
}
