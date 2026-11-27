package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.admin.AdminStaffClient;
import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.IdentityAuthClient;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AdminDoctorAssignmentPageTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IdentityAuthClient identityAuthClient;

    @MockitoBean
    private AdminStaffClient adminStaffClient;

    @Test
    @WithMockUser(roles = "DOCTOR")
    void nonAdminCannotAccessDoctorOrAssistantManagementPages() throws Exception {
        mvc.perform(get("/admin/doctors")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/assistants")).andExpect(status().isForbidden());
    }

    @Test
    void doctorAndAssistantManagementPagesRenderEligibleAssistantsAndHandleActions() throws Exception {
        AuthenticatedUser admin = new AuthenticatedUser(
                UUID.randomUUID(), "Farhana Kabir", "admin@medibee.local", "ADMIN", "ACTIVE", "admin-jwt");
        when(identityAuthClient.login("admin@medibee.local", "MediBee123!")).thenReturn(admin);

        UUID docId = UUID.randomUUID();
        UUID eligibleAsstId = UUID.randomUUID();
        UUID assignedAsstId = UUID.randomUUID();

        AdminStaffClient.StaffAccountView doctor = new AdminStaffClient.StaffAccountView(
                docId, "Dr. Nusrat Jahan", "doctor@medibee.local", "+8801711000002",
                "DOCTOR", "ACTIVE", "BMDC-D-1024", "Internal Medicine", null, List.of(), Instant.now());
        AdminStaffClient.StaffAccountView eligibleAssistant = new AdminStaffClient.StaffAccountView(
                eligibleAsstId, "Tariq Hasan", "tariq@medibee.local", "+8801711000003",
                "ASSISTANT", "ACTIVE", null, null, "Outpatient Triage", List.of(), Instant.now());
        AdminStaffClient.StaffAccountView assignedAssistant = new AdminStaffClient.StaffAccountView(
                assignedAsstId, "Busy Assistant", "busy@medibee.local", "+8801711000004",
                "ASSISTANT", "ACTIVE", null, null, "Cardiology Desk", List.of(), Instant.now());

        AdminStaffClient.DoctorAssignmentView activeAssignment = new AdminStaffClient.DoctorAssignmentView(
                UUID.randomUUID(),
                docId, "Dr. Nusrat Jahan", "doctor@medibee.local", "BMDC-D-1024", "Internal Medicine", "ACTIVE",
                assignedAsstId, "Busy Assistant", "busy@medibee.local", "Cardiology Desk", "ACTIVE",
                true, Instant.now(), null, "Assigned");

        when(adminStaffClient.getAssignmentOverview("admin-jwt"))
                .thenReturn(new AdminStaffClient.DoctorManagementOverviewView(
                        List.of(new AdminStaffClient.DoctorOverviewItemView(doctor, activeAssignment)),
                        List.of(
                                new AdminStaffClient.AssistantOverviewItemView(eligibleAssistant, null),
                                new AdminStaffClient.AssistantOverviewItemView(assignedAssistant, activeAssignment)),
                        List.of(eligibleAssistant),
                        List.of()));

        when(adminStaffClient.assignOrReassignAssistant("admin-jwt", docId, eligibleAsstId, null))
                .thenReturn(activeAssignment);
        when(adminStaffClient.unassignDoctor("admin-jwt", docId, null))
                .thenReturn(activeAssignment);

        MvcResult loginResult = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "admin@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mvc.perform(get("/admin/doctors").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. Nusrat Jahan")))
                .andExpect(content().string(containsString("Tariq Hasan")))
                .andExpect(content().string(not(containsString("<option value=\"" + assignedAsstId + "\""))));

        mvc.perform(get("/admin/assistants").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Busy Assistant")))
                .andExpect(content().string(containsString("Unassign from Doctor")));

        mvc.perform(post("/admin/doctors/{id}/assign", docId)
                        .session(session)
                        .with(csrf())
                        .param("assistantId", eligibleAsstId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/doctors"));

        verify(adminStaffClient).assignOrReassignAssistant("admin-jwt", docId, eligibleAsstId, null);

        mvc.perform(post("/admin/doctors/{id}/unassign", docId)
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/doctors"));

        verify(adminStaffClient).unassignDoctor("admin-jwt", docId, null);
    }
}
