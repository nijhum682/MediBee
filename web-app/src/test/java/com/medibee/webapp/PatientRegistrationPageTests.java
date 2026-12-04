package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PatientRegistrationPageTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void registerHubLinksToPatientSignup() throws Exception {
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/register/patient")));
    }

    @Test
    void rendersPatientRegistrationForm() throws Exception {
        mvc.perform(get("/register/patient"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create patient account")))
                .andExpect(content().string(containsString("name=\"fullName\"")))
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"phone\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(containsString("name=\"confirmPassword\"")));
    }

    @Test
    void rejectsInvalidFormAndNeverEchoesPassword() throws Exception {
        mvc.perform(post("/register/patient")
                        .with(csrf())
                        .param("fullName", "Nadia Rahman")
                        .param("email", "bad-email")
                        .param("phone", "123")
                        .param("password", "SecretPass123")
                        .param("confirmPassword", "DifferentPass123"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Enter a valid email address.")))
                .andExpect(content().string(containsString("Passwords do not match.")))
                .andExpect(content().string(not(containsString("SecretPass123"))))
                .andExpect(content().string(not(containsString("DifferentPass123"))));
    }

    @Test
    void requiresCsrfTokenOnRegistrationSubmit() throws Exception {
        mvc.perform(post("/register/patient")
                        .param("fullName", "Nadia Rahman")
                        .param("email", "nadia@example.com")
                        .param("phone", "01711000111")
                        .param("password", "StrongPass123")
                        .param("confirmPassword", "StrongPass123"))
                .andExpect(status().isForbidden());
    }
}
