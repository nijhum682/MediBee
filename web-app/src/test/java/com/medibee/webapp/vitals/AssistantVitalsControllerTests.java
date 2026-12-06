package com.medibee.webapp.vitals;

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
@WithMockUser(roles = "ASSISTANT")
class AssistantVitalsControllerTests {

    private static final Pattern CSRF_INPUT =
            Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mvc;

    @Test
    void rendersAssistantVitalsPage() throws Exception {
        mvc.perform(get("/assistant/vitals"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Patient Vitals Entry")))
                .andExpect(content().string(containsString("Visit Vitals Summary")));
    }

    @Test
    void rejectsInvalidAppointmentIdOnVitalsSubmit() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult formResult = mvc.perform(get("/assistant/vitals").session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_INPUT.matcher(formResult.getResponse().getContentAsString());
        String csrfToken = matcher.find() ? matcher.group(1) : "";

        mvc.perform(post("/assistant/vitals")
                        .session(session)
                        .param("_csrf", csrfToken)
                        .param("appointmentId", "not-a-uuid"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid Appointment ID format.")));
    }
}
