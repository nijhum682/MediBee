package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.IdentityAuthClient;
import com.medibee.webapp.directory.DoctorDirectoryClient;
import com.medibee.webapp.directory.DoctorDirectoryClient.DepartmentView;
import com.medibee.webapp.directory.DoctorDirectoryClient.DirectoryPolicyView;
import com.medibee.webapp.directory.DoctorDirectoryClient.DoctorSelfProfileView;
import com.medibee.webapp.directory.DoctorDirectoryClient.PublicDoctorProfileView;
import com.medibee.webapp.directory.DoctorDirectoryClient.PublicDoctorSummaryView;
import com.medibee.webapp.directory.DoctorDirectoryClient.ScheduleSlotView;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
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
class DoctorDirectoryPageTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IdentityAuthClient identityAuthClient;

    @MockitoBean
    private DoctorDirectoryClient directoryClient;

    @Test
    void guestCanSearchDirectoryAndViewPublicProfile() throws Exception {
        UUID deptId = UUID.randomUUID();
        UUID docId = UUID.randomUUID();
        UUID hiddenId = UUID.randomUUID();

        DepartmentView dept = new DepartmentView(deptId, "Internal Medicine", "IMED", "Adult care", true, Instant.now());
        ScheduleSlotView slot = new ScheduleSlotView(
                UUID.randomUUID(), docId, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(13, 0),
                20, 12, "Room 204", true, Instant.now());
        PublicDoctorSummaryView summary = new PublicDoctorSummaryView(
                docId, "Dr. Nusrat Jahan", deptId, "Internal Medicine", "Internal Medicine",
                "Senior Consultant", "MBBS, FCPS", 11, "Room 204", 800,
                "BMDC-••••-1024", true, List.of(slot));
        PublicDoctorProfileView profile = new PublicDoctorProfileView(
                docId, "Dr. Nusrat Jahan", deptId, "Internal Medicine", "Internal Medicine",
                "Senior Consultant", "MBBS, FCPS", "Preventive adult care", 11, "Room 204", 800,
                "BMDC-••••-1024", true, "MASKED", List.of(slot));

        when(directoryClient.listActiveDepartments()).thenReturn(List.of(dept));
        when(directoryClient.searchPublicDoctors("Nusrat", null)).thenReturn(List.of(summary));
        when(directoryClient.getPublicDoctorProfile(docId)).thenReturn(Optional.of(profile));
        when(directoryClient.getPublicDoctorProfile(hiddenId)).thenReturn(Optional.empty());

        mvc.perform(get("/doctors").param("q", "Nusrat"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. Nusrat Jahan")))
                .andExpect(content().string(containsString("BMDC-••••-1024")))
                .andExpect(content().string(containsString("Internal Medicine")));

        mvc.perform(get("/doctors/{id}", docId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Weekly Consultation Schedule")))
                .andExpect(content().string(containsString("MONDAY")));

        mvc.perform(get("/doctors/{id}", hiddenId))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Doctor profile is unavailable")));
    }

    @Test
    @WithMockUser(roles = "PATIENT")
    void patientCannotAccessDoctorOrAdminDirectoryManagement() throws Exception {
        mvc.perform(get("/doctor/profile")).andExpect(status().isForbidden());
        mvc.perform(get("/doctor/schedules")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/departments")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/doctors")).andExpect(status().isForbidden());
    }

    @Test
    void doctorCanManageProfileAndSchedules() throws Exception {
        UUID docId = UUID.randomUUID();
        AuthenticatedUser doctor = new AuthenticatedUser(
                docId, "Dr. Nusrat Jahan", "doctor@medibee.local", "DOCTOR", "ACTIVE", "doc-jwt");
        when(identityAuthClient.login("doctor@medibee.local", "MediBee123!")).thenReturn(doctor);

        DoctorSelfProfileView selfProfile = new DoctorSelfProfileView(
                docId, "Dr. Nusrat Jahan", "doctor@medibee.local", "+8801711000002", "ACTIVE",
                "BMDC-D-1024", null, "Internal Medicine", "Internal Medicine", "Senior Consultant",
                "MBBS, FCPS", "Bio", 11, "Room 204", 800, true, "SHOW_PUBLIC", List.of());

        when(directoryClient.getMyProfile("doc-jwt")).thenReturn(selfProfile);
        when(directoryClient.listActiveDepartments()).thenReturn(List.of());
        when(directoryClient.updateMyProfile(eq("doc-jwt"), any())).thenReturn(selfProfile);

        MvcResult loginResult = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "doctor@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mvc.perform(get("/doctor/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Professional Profile")));

        mvc.perform(post("/doctor/profile").session(session).with(csrf())
                        .param("specialization", "Internal Medicine")
                        .param("title", "Senior Consultant")
                        .param("published", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/profile"));

        verify(directoryClient).updateMyProfile(eq("doc-jwt"), any());

        mvc.perform(get("/doctor/schedules").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Weekly Consultation Hours")));

        mvc.perform(post("/doctor/schedules").session(session).with(csrf())
                        .param("dayOfWeek", "TUESDAY")
                        .param("startTime", "10:00")
                        .param("endTime", "13:00")
                        .param("slotDurationMinutes", "20")
                        .param("maxPatients", "10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/doctor/schedules"));

        verify(directoryClient).addMySchedule(eq("doc-jwt"), any());
    }

    @Test
    void adminCanManageDepartmentsAndBmdcPolicy() throws Exception {
        UUID adminId = UUID.randomUUID();
        AuthenticatedUser admin = new AuthenticatedUser(
                adminId, "Farhana Kabir", "admin@medibee.local", "ADMIN", "ACTIVE", "admin-jwt");
        when(identityAuthClient.login("admin@medibee.local", "MediBee123!")).thenReturn(admin);
        when(directoryClient.listAllDepartments("admin-jwt")).thenReturn(List.of());
        when(directoryClient.getDirectoryPolicy("admin-jwt"))
                .thenReturn(new DirectoryPolicyView("SHOW_PUBLIC", Instant.now(), "system"));

        MvcResult loginResult = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "admin@medibee.local")
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);

        mvc.perform(get("/admin/departments").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hospital BMDC Visibility Policy")));

        mvc.perform(post("/admin/directory/policy").session(session).with(csrf())
                        .param("bmdcVisibility", "MASKED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/departments"));

        verify(directoryClient).updateDirectoryPolicy("admin-jwt", "MASKED");
    }
}
