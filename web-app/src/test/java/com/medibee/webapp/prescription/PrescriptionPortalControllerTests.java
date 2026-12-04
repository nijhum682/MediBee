package com.medibee.webapp.prescription;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PrescriptionPortalControllerTests {

    private static final Pattern CSRF_INPUT =
            Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mvc;

    @Test
    void rendersDoctorPrescriptionForm() throws Exception {
        mvc.perform(get("/doctor/prescriptions"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Doctor Consultation &amp; E-Prescription")))
                .andExpect(content().string(containsString("Patient Symptoms &amp; Vitals")));
    }

    @Test
    void rendersPatientPrescriptionsListPage() throws Exception {
        mvc.perform(get("/patient/prescriptions"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My Prescriptions")));
    }

    @Test
    void rejectsMissingMedicineFieldsOnSubmit() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult page = mvc.perform(get("/doctor/prescriptions").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_INPUT.matcher(page.getResponse().getContentAsString());
        String csrfToken = matcher.find() ? matcher.group(1) : "";

        mvc.perform(post("/doctor/prescriptions")
                        .session(session)
                        .param("_csrf", csrfToken)
                        .param("appointmentId", "44444444-4444-4444-4444-444444444444")
                        .param("medicineName", "")
                        .param("dosage", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Medicine name, dosage, frequency, and duration are required.")));
    }
}
