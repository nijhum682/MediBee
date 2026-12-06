package com.medibee.webapp.patient;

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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "PATIENT")
class PatientPortalControllerTests {

    private static final Pattern CSRF_INPUT =
            Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mvc;

    @Test
    void rendersPatientDashboardWithOfflineFallback() throws Exception {
        mvc.perform(get("/patient/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Patient Dashboard")))
                .andExpect(content().string(containsString("Book Appointment")))
                .andExpect(content().string(containsString("Previous Visits")));
    }

    @Test
    void rendersPatientProfileForm() throws Exception {
        mvc.perform(get("/patient/profile"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("My Medical Profile")))
                .andExpect(content().string(containsString("Full Name")));
    }

    @Test
    void rejectsBlankFullNameOnProfileSubmit() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult formResult = mvc.perform(get("/patient/profile").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_INPUT.matcher(formResult.getResponse().getContentAsString());
        String csrfToken = matcher.find() ? matcher.group(1) : "";

        mvc.perform(post("/patient/profile")
                        .session(session)
                        .param("_csrf", csrfToken)
                        .param("fullName", "   "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Full name is required.")));
    }
}
