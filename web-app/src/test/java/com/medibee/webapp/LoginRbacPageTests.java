package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.auth.AccountBlockedAuthenticationException;
import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.IdentityAuthClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class LoginRbacPageTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IdentityAuthClient identityAuthClient;

    @Test
    void loginRedirectsEachRoleToItsDashboardAndRendersSharedLayout() throws Exception {
        for (String[] pair : new String[][]{
            {"patient@medibee.local", "PATIENT", "/patient/dashboard", "Patient Portal"},
            {"doctor@medibee.local", "DOCTOR", "/doctor/dashboard", "Doctor Workspace"},
            {"assistant@medibee.local", "ASSISTANT", "/assistant/dashboard", "Medical Assistant Workspace"},
            {"admin@medibee.local", "ADMIN", "/admin/dashboard", "Hospital Administration"}
        }) {
            AuthenticatedUser user = new AuthenticatedUser(
                    UUID.randomUUID(), "Test User", pair[0], pair[1], "ACTIVE", "jwt-token");
            when(identityAuthClient.login(pair[0], "MediBee123!")).thenReturn(user);
            when(identityAuthClient.fetchProtectedSummary(anyString(), anyString()))
                    .thenReturn(Map.of("scope", pair[1]));

            MvcResult loginResult = mvc.perform(post("/login")
                            .with(csrf())
                            .param("email", pair[0])
                            .param("password", "MediBee123!"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl(pair[2]))
                    .andReturn();

            MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
            mvc.perform(get(pair[2]).session(session))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(pair[3])))
                    .andExpect(content().string(containsString("Logout")));
        }
    }

    @Test
    void wrongCredentialsFailAndRenderError() throws Exception {
        when(identityAuthClient.login("patient@medibee.local", "WrongPass"))
                .thenThrow(new BadCredentialsException("Invalid email or password."));

        mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "patient@medibee.local")
                        .param("password", "WrongPass"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=credentials"));

        mvc.perform(get("/login").param("error", "credentials"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid email or password.")));
    }

    @Test
    void pendingAndSuspendedStaffAreBlockedFromLogin() throws Exception {
        when(identityAuthClient.login("pending@medibee.local", "MediBee123!"))
                .thenThrow(new AccountBlockedAuthenticationException("ACCOUNT_PENDING", "Pending"));
        when(identityAuthClient.login("suspended@medibee.local", "MediBee123!"))
                .thenThrow(new AccountBlockedAuthenticationException("ACCOUNT_SUSPENDED", "Suspended"));

        mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "pending@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=pending"));

        mvc.perform(get("/login").param("error", "pending"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pending administrator approval")));

        mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "suspended@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=suspended"));

        mvc.perform(get("/login").param("error", "suspended"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("suspended")));
    }

    @Test
    void protectedRoutesRejectUnauthenticatedAndWrongRole() throws Exception {
        mvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        AuthenticatedUser patient = new AuthenticatedUser(
                UUID.randomUUID(), "Patient User", "patient@medibee.local", "PATIENT", "ACTIVE", "jwt-token");
        when(identityAuthClient.login("patient@medibee.local", "MediBee123!")).thenReturn(patient);

        MvcResult loginResult = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "patient@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        mvc.perform(get("/admin/dashboard").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void csrfProtectionEnforcedAndLogoutInvalidatesSession() throws Exception {
        mvc.perform(post("/login")
                        .param("email", "doctor@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().isForbidden());

        AuthenticatedUser doctor = new AuthenticatedUser(
                UUID.randomUUID(), "Dr. Nusrat", "doctor@medibee.local", "DOCTOR", "ACTIVE", "jwt-token");
        when(identityAuthClient.login("doctor@medibee.local", "MediBee123!")).thenReturn(doctor);
        when(identityAuthClient.fetchProtectedSummary(anyString(), anyString()))
                .thenReturn(Map.of("scope", "DOCTOR"));

        MvcResult loginResult = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "doctor@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mvc.perform(post("/logout").session(session))
                .andExpect(status().isForbidden());

        mvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        mvc.perform(get("/doctor/dashboard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
