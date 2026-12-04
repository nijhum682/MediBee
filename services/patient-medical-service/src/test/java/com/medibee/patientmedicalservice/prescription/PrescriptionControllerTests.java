package com.medibee.patientmedicalservice.prescription;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medibee.patientmedicalservice.security.RequestIdentityResolver;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "medibee.security.allow-header-identity=true",
        "medibee.clinical.verify-remote=false"
})
class PrescriptionControllerTests {

    private static final UUID DEMO_PATIENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID DEMO_DOCTOR_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void doctorIssuesPrescriptionAndPatientDownloadsPdf() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        String payload = """
                {
                  "diagnosisSummary": "Acute pharyngitis",
                  "generalInstructions": "Warm salt water gargle twice daily",
                  "items": [
                    {
                      "medicineName": "Paracetamol",
                      "dosage": "500mg",
                      "frequency": "1+0+1",
                      "duration": "5 days",
                      "instructions": "After food"
                    }
                  ]
                }
                """;

        MvcResult issued = mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/prescription")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].medicineName").value("Paracetamol"))
                .andReturn();

        JsonNode json = objectMapper.readTree(issued.getResponse().getContentAsString());
        String prescriptionId = json.get("id").asText();

        mvc.perform(get("/api/v1/medical/prescriptions/" + prescriptionId)
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_PATIENT_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosisSummary").value("Acute pharyngitis"));

        mvc.perform(get("/api/v1/medical/prescriptions/" + prescriptionId + "/pdf")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_PATIENT_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("prescription-" + prescriptionId + ".pdf")))
                .andExpect(content().string(containsString("%PDF-1.4")));
    }

    @Test
    void blocksNonDoctorFromIssuingAndOtherPatientFromReading() throws Exception {
        UUID appointmentId = UUID.randomUUID();
        String payload = """
                {
                  "items": [
                    {
                      "medicineName": "Cetirizine",
                      "dosage": "10mg",
                      "frequency": "0+0+1",
                      "duration": "7 days"
                    }
                  ]
                }
                """;

        mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/prescription")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_PATIENT_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        MvcResult issued = mvc.perform(put("/api/v1/medical/appointments/" + appointmentId + "/prescription")
                        .header(RequestIdentityResolver.HEADER_USER_ID, DEMO_DOCTOR_ID.toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();

        String prescriptionId = objectMapper.readTree(issued.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(get("/api/v1/medical/prescriptions/" + prescriptionId + "/pdf")
                        .header(RequestIdentityResolver.HEADER_USER_ID, UUID.randomUUID().toString())
                        .header(RequestIdentityResolver.HEADER_USER_ROLE, "PATIENT"))
                .andExpect(status().isForbidden());
    }
}
