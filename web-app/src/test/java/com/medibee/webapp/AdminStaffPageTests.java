package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.admin.AdminCreateStaffForm;
import com.medibee.webapp.admin.AdminStaffClient;
import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.IdentityAuthClient;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
class AdminStaffPageTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IdentityAuthClient identityAuthClient;

    @MockitoBean
    private AdminStaffClient adminStaffClient;

    @Test
    @WithMockUser(roles = "DOCTOR")
    void nonAdminCannotAccessAdminApprovalPages() throws Exception {
        mvc.perform(get("/admin/dashboard")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/staff")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/staff/new")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/audit-logs")).andExpect(status().isForbidden());
    }

    @Test
    void adminDashboardStaffListDetailAndActionsRenderCleanly() throws Exception {
        UUID staffId = UUID.randomUUID();
        AuthenticatedUser admin = new AuthenticatedUser(
                UUID.randomUUID(), "Farhana Kabir", "admin@medibee.local", "ADMIN", "ACTIVE", "admin-jwt");
        when(identityAuthClient.login("admin@medibee.local", "MediBee123!")).thenReturn(admin);
        when(identityAuthClient.fetchProtectedSummary("/api/v1/identity/admin/overview", "admin-jwt"))
                .thenReturn(Map.of("scope", "ADMIN"));

        AdminStaffClient.StaffAccountView pendingDoc = new AdminStaffClient.StaffAccountView(
                staffId, "Dr. Pending Review", "pending@medibee.local", "+8801711000005",
                "DOCTOR", "PENDING", "BMDC-P-4410", "Cardiology", null, List.of(), Instant.now());
        AdminStaffClient.AuditLogView auditLog = new AdminStaffClient.AuditLogView(
                UUID.randomUUID(), staffId, "pending@medibee.local", "Dr. Pending Review",
                "APPROVED", "PENDING", "ACTIVE", "Verified", admin.id(), admin.email(), admin.fullName(), Instant.now());

        when(adminStaffClient.listStaff(eq("admin-jwt"), any(), any()))
                .thenReturn(new AdminStaffClient.StaffListView(
                        List.of(pendingDoc),
                        new AdminStaffClient.StaffCountsView(4, 1, 2, 1, 0)));
        when(adminStaffClient.getStaffDetail("admin-jwt", staffId))
                .thenReturn(new AdminStaffClient.StaffDetailView(pendingDoc, List.of(auditLog)));
        when(adminStaffClient.approveStaff("admin-jwt", staffId, "Verified"))
                .thenReturn(new AdminStaffClient.StaffDetailView(pendingDoc, List.of(auditLog)));
        when(adminStaffClient.createStaff(eq("admin-jwt"), any(AdminCreateStaffForm.class)))
                .thenReturn(new AdminStaffClient.StaffDetailView(pendingDoc, List.of(auditLog)));

        MvcResult login = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "admin@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mvc.perform(get("/admin/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Pending Review")))
                .andExpect(content().string(containsString("Dr. Pending Review")));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"#contact\"")))
                .andExpect(content().string(containsString("<h2>Contact us</h2>")));

        mvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("href=\"#contact\""))))
                .andExpect(content().string(not(containsString("<h2>Contact us</h2>"))));

        mvc.perform(get("/admin/staff").session(session))
                .andExpect(content().string(not(containsString("href=\"#contact\""))))
                .andExpect(content().string(not(containsString("<h2>Contact us</h2>"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BMDC-P-4410")));

        mvc.perform(get("/admin/staff/{id}", staffId).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Account &amp; Credentials")))
                .andExpect(content().string(containsString("Decision &amp; Status Management")))
                .andExpect(content().string(not(containsString("Auditable Decision History"))));

        mvc.perform(post("/admin/staff/{id}/approve", staffId)
                        .session(session)
                        .with(csrf())
                        .param("note", "Verified"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/staff/" + staffId));
        verify(adminStaffClient).approveStaff("admin-jwt", staffId, "Verified");

        mvc.perform(get("/admin/staff/new").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create staff account")));

        mvc.perform(post("/admin/staff/new")
                        .session(session)
                        .with(csrf())
                        .param("fullName", "Dr. New Hire")
                        .param("email", "newhire@medibee.local")
                        .param("phone", "+8801711000099")
                        .param("password", "StrongPass123")
                        .param("role", "DOCTOR")
                        .param("bmdcNumber", "BMDC-NEW-1")
                        .param("status", "ACTIVE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/staff/" + staffId));

        mvc.perform(get("/admin/audit-logs").session(session))
                .andExpect(status().isNotFound());
    }
}
