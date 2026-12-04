package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.appointments.CheckInGatewayClient;
import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInActionResult;
import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInAppointmentView;
import com.medibee.webapp.appointments.CheckInGatewayClient.SearchResult;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CheckInPageTests {

    private static final UUID ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    CheckInGatewayClient checkInClient;

    @Test
    void rendersSearchResultsAndProcessesCheckIn() throws Exception {
        when(checkInClient.searchAppointments(eq(ASSISTANT_ID), eq("ASSISTANT"), any(LocalDate.class), eq("MB-20261202")))
                .thenReturn(new SearchResult(List.of(sampleView("ACCEPTED", null)), null));
        when(checkInClient.checkIn(ASSISTANT_ID, "ASSISTANT", APPOINTMENT_ID))
                .thenReturn(new CheckInActionResult(sampleView("CHECKED_IN", Instant.now()), null));

        mvc.perform(get("/appointments/check-in")
                        .param("date", "2026-12-02")
                        .param("query", "MB-20261202"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MB-20261202-333333")))
                .andExpect(content().string(containsString("Check in patient")));

        mvc.perform(post("/appointments/check-in/{id}", APPOINTMENT_ID)
                        .with(csrf())
                        .param("date", "2026-12-02")
                        .param("query", "MB-20261202"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/check-in?date=2026-12-02&query=MB-20261202"))
                .andExpect(flash().attributeExists("successMessage"));
    }

    @Test
    void showsErrorFlashWhenUnauthorizedAssistantAttemptsCheckIn() throws Exception {
        when(checkInClient.checkIn(ASSISTANT_ID, "ASSISTANT", APPOINTMENT_ID))
                .thenReturn(new CheckInActionResult(
                        null, "Only the assigned assistant or authorized staff may check in this appointment"));

        mvc.perform(post("/appointments/check-in/{id}", APPOINTMENT_ID).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/check-in"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    private CheckInAppointmentView sampleView(String status, Instant checkedInAt) {
        return new CheckInAppointmentView(
                APPOINTMENT_ID,
                "MB-20261202-333333",
                DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                PATIENT_ID,
                LocalDate.of(2026, 12, 2),
                "09:00",
                "09:15",
                "Asia/Dhaka",
                status,
                "Follow-up",
                checkedInAt,
                checkedInAt != null ? ASSISTANT_ID : null);
    }
}
