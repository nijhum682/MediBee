package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class StaffRegistrationPageTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void registerPageLinksToSeparateDoctorAndAssistantForms() throws Exception {
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/register/doctor")))
                .andExpect(content().string(containsString("/register/assistant")));
    }

    @Test
    void adminSignupIsLinkedAndRendersForVisitors() throws Exception {
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/register/admin\"")));
        mvc.perform(get("/register/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/register/admin\"")))
                .andExpect(content().string(containsString("Admin signup code")));
    }

    @Test
    void separateDoctorAndAssistantSignupPagesRender() throws Exception {
        mvc.perform(get("/register/doctor"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Doctor signup")))
                .andExpect(content().string(containsString("BMDC registration number")))
                .andExpect(content().string(containsString("action=\"/register/doctor\"")));

        mvc.perform(get("/register/assistant"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Medical assistant signup")))
                .andExpect(content().string(containsString("Department")))
                .andExpect(content().string(containsString("action=\"/register/assistant\"")));
    }

    @Test
    void requiresCsrfTokenOnStaffSignupPosts() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents", "cert.pdf", "application/pdf", "pdf".getBytes());

        mvc.perform(multipart("/register/doctor").file(doc))
                .andExpect(status().isForbidden());

        mvc.perform(multipart("/register/assistant").file(doc))
                .andExpect(status().isForbidden());
    }

    @Test
    void showsValidationErrorsWhenDoctorFormMissingBmdcOrDocuments() throws Exception {
        mvc.perform(multipart("/register/doctor")
                        .with(csrf())
                        .param("fullName", "Dr. Test")
                        .param("email", "dr.test@medibee.org")
                        .param("phone", "+8801711000000")
                        .param("password", "StrongPass123")
                        .param("confirmPassword", "StrongPass123")
                        .param("bmdcNumber", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BMDC registration number is required")))
                .andExpect(content().string(containsString("At least one verification document")));
    }

    @Test
    void unauthenticatedAndPendingStaffCannotAccessStaffDashboard() throws Exception {
        mvc.perform(get("/staff/dashboard"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = {"DOCTOR", "PENDING_STAFF"})
    void pendingStaffRoleCannotAccessStaffDashboard() throws Exception {
        mvc.perform(get("/staff/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = {"PATIENT"})
    void patientRoleCannotAccessStaffDashboard() throws Exception {
        mvc.perform(get("/staff/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = {"DOCTOR"})
    void approvedStaffCanAccessStaffDashboard() throws Exception {
        mvc.perform(get("/staff/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Staff Dashboard")));
    }
}
