package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.appointments.CheckInGatewayClient;
import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInAppointmentView;
import com.medibee.webapp.appointments.QueueGatewayClient;
import com.medibee.webapp.appointments.QueueGatewayClient.BoardResult;
import com.medibee.webapp.appointments.QueueGatewayClient.QueueBoardView;
import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.IdentityAuthClient;
import com.medibee.webapp.auth.StaffWorkspaceGatewayClient;
import com.medibee.webapp.auth.StaffWorkspaceGatewayClient.DoctorUpcomingAppointmentView;
import com.medibee.webapp.auth.StaffWorkspaceGatewayClient.DoctorVisitHistoryView;
import com.medibee.webapp.auth.StaffWorkspaceGatewayClient.MyAssignmentView;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class DoctorAssistantDashboardIsolationTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private IdentityAuthClient identityAuthClient;

    @MockitoBean
    private StaffWorkspaceGatewayClient workspaceClient;

    @MockitoBean
    private CheckInGatewayClient checkInGatewayClient;

    @MockitoBean
    private QueueGatewayClient queueGatewayClient;

    @Test
    void twoDoctorsAndTwoAssistantsSeeOnlyTheirOwnWorkspaces() throws Exception {
        UUID doc1Id = UUID.randomUUID();
        UUID doc2Id = UUID.randomUUID();
        UUID asst1Id = UUID.randomUUID();
        UUID asst2Id = UUID.randomUUID();
        UUID appt1Id = UUID.randomUUID();
        UUID appt2Id = UUID.randomUUID();
        UUID patient1Id = UUID.randomUUID();
        UUID patient2Id = UUID.randomUUID();
        UUID rx1Id = UUID.randomUUID();
        UUID rx2Id = UUID.randomUUID();
        LocalDate today = LocalDate.now();

        AuthenticatedUser doc1 = new AuthenticatedUser(doc1Id, "Dr. One", "doc1@medibee.local", "DOCTOR", "ACTIVE", "jwt-doc1");
        AuthenticatedUser doc2 = new AuthenticatedUser(doc2Id, "Dr. Two", "doc2@medibee.local", "DOCTOR", "ACTIVE", "jwt-doc2");
        AuthenticatedUser asst1 = new AuthenticatedUser(asst1Id, "Asst One", "asst1@medibee.local", "ASSISTANT", "ACTIVE", "jwt-asst1");
        AuthenticatedUser asst2 = new AuthenticatedUser(asst2Id, "Asst Two", "asst2@medibee.local", "ASSISTANT", "ACTIVE", "jwt-asst2");

        when(identityAuthClient.fetchProtectedSummary(anyString(), anyString())).thenReturn(Map.of("scope", "STAFF"));
        when(identityAuthClient.login("doc1@medibee.local", "MediBee123!")).thenReturn(doc1);
        when(identityAuthClient.login("doc2@medibee.local", "MediBee123!")).thenReturn(doc2);
        when(identityAuthClient.login("asst1@medibee.local", "MediBee123!")).thenReturn(asst1);
        when(identityAuthClient.login("asst2@medibee.local", "MediBee123!")).thenReturn(asst2);

        MyAssignmentView assign1 = new MyAssignmentView(
                UUID.randomUUID(), doc1Id, "Dr. One", "doc1@medibee.local", "BMDC-101", "Cardiology",
                asst1Id, "Asst One", "asst1@medibee.local", "Cardiology", true);
        MyAssignmentView assign2 = new MyAssignmentView(
                UUID.randomUUID(), doc2Id, "Dr. Two", "doc2@medibee.local", "BMDC-202", "Neurology",
                asst2Id, "Asst Two", "asst2@medibee.local", "Neurology", true);

        when(workspaceClient.fetchMyAssignment("jwt-doc1")).thenReturn(Optional.of(assign1));
        when(workspaceClient.fetchMyAssignment("jwt-asst1")).thenReturn(Optional.of(assign1));
        when(workspaceClient.fetchMyAssignment("jwt-doc2")).thenReturn(Optional.of(assign2));
        when(workspaceClient.fetchMyAssignment("jwt-asst2")).thenReturn(Optional.of(assign2));

        when(workspaceClient.fetchDoctorUpcomingAppointments(eq(doc1), any())).thenReturn(List.of(
                new DoctorUpcomingAppointmentView(appt1Id, "MB-DOC1-01", doc1Id, patient1Id, today, "09:30", "09:45", "IN_QUEUE", "Checkup", 1, "WAITING")));
        when(workspaceClient.fetchDoctorUpcomingAppointments(eq(doc2), any())).thenReturn(List.of(
                new DoctorUpcomingAppointmentView(appt2Id, "MB-DOC2-01", doc2Id, patient2Id, today, "10:00", "10:15", "BOOKED", "Headache", 2, "WAITING")));

        when(workspaceClient.fetchDoctorCompletedVisits(doc1)).thenReturn(List.of(
                new DoctorVisitHistoryView(UUID.randomUUID(), appt1Id, patient1Id, doc1Id, "Chest Pain", "Stable", "COMPLETED", rx1Id, Instant.now())));
        when(workspaceClient.fetchDoctorCompletedVisits(doc2)).thenReturn(List.of(
                new DoctorVisitHistoryView(UUID.randomUUID(), appt2Id, patient2Id, doc2Id, "Migraine", "Tension", "COMPLETED", rx2Id, Instant.now())));

        when(checkInGatewayClient.searchAppointments(eq(asst1Id), eq("ASSISTANT"), any(), any()))
                .thenReturn(new CheckInGatewayClient.SearchResult(List.of(
                        new CheckInAppointmentView(appt1Id, "MB-DOC1-01", doc1Id, "Dr. One", "Cardiology", patient1Id, today, "09:30", "09:45", "Asia/Dhaka", "BOOKED", "Checkup", null, null)), null));
        when(checkInGatewayClient.searchAppointments(eq(asst2Id), eq("ASSISTANT"), any(), any()))
                .thenReturn(new CheckInGatewayClient.SearchResult(List.of(
                        new CheckInAppointmentView(appt2Id, "MB-DOC2-01", doc2Id, "Dr. Two", "Neurology", patient2Id, today, "10:00", "10:15", "Asia/Dhaka", "BOOKED", "Headache", null, null)), null));

        when(queueGatewayClient.fetchCurrentBoard(eq(asst1Id), eq("ASSISTANT"), any()))
                .thenReturn(new BoardResult(new QueueBoardView(null, doc1Id, "Dr. One", "Cardiology", today, false, "NOT_OPENED", 1, null, List.of(), List.of(), List.of()), null));
        when(queueGatewayClient.fetchCurrentBoard(eq(asst2Id), eq("ASSISTANT"), any()))
                .thenReturn(new BoardResult(new QueueBoardView(null, doc2Id, "Dr. Two", "Neurology", today, false, "NOT_OPENED", 1, null, List.of(), List.of(), List.of()), null));

        MockHttpSession doc1Session = login("doc1@medibee.local");
        MockHttpSession doc2Session = login("doc2@medibee.local");
        MockHttpSession asst1Session = login("asst1@medibee.local");
        MockHttpSession asst2Session = login("asst2@medibee.local");

        mvc.perform(get("/doctor/dashboard").session(doc1Session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MB-DOC1-01")))
                 .andExpect(content().string(containsString("View Details")))
                .andExpect(content().string(containsString("View Details")))
                .andExpect(content().string(containsString("/doctor/prescriptions?appointmentId=" + appt1Id)))
                .andExpect(content().string(not(containsString("MB-DOC2-01"))))
                .andExpect(content().string(not(containsString("Migraine"))));

        mvc.perform(get("/doctor/dashboard").session(doc2Session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MB-DOC2-01")))
                 .andExpect(content().string(containsString("View Details")))
                .andExpect(content().string(not(containsString("MB-DOC1-01"))))
                .andExpect(content().string(not(containsString("Chest Pain"))));

        mvc.perform(get("/assistant/dashboard").session(asst1Session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. One")))
                .andExpect(content().string(containsString("MB-DOC1-01")))
                .andExpect(content().string(containsString("Doctor Schedule")))
                .andExpect(content().string(not(containsString("Dr. Two"))))
                .andExpect(content().string(not(containsString("MB-DOC2-01"))));

        mvc.perform(get("/assistant/dashboard").session(asst2Session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. Two")))
                .andExpect(content().string(containsString("MB-DOC2-01")))
                .andExpect(content().string(not(containsString("Dr. One"))))
                .andExpect(content().string(not(containsString("MB-DOC1-01"))));

        // Role boundaries enforced
        mvc.perform(get("/assistant/dashboard").session(doc1Session)).andExpect(status().isForbidden());
        mvc.perform(get("/doctor/dashboard").session(asst1Session)).andExpect(status().isForbidden());
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/login")
                        .with(csrf())
                        .param("email", email)
                        .param("password", "MediBee123!"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
