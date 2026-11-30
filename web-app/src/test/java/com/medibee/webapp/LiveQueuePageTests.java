package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.appointments.LiveQueueGatewayClient;
import com.medibee.webapp.appointments.LiveQueueGatewayClient.LiveQueueResult;
import com.medibee.webapp.appointments.LiveQueueGatewayClient.LiveQueueStatusView;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class LiveQueuePageTests {

    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LiveQueueGatewayClient liveQueueClient;

    @Test
    void rendersLiveQueueProgressWithEstimateLabelAndPollingEndpoint() throws Exception {
        var view = new LiveQueueStatusView(
                APPOINTMENT_ID,
                "MB-20261202-333333",
                DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                LocalDate.of(2026, 12, 2),
                "09:30",
                "09:45",
                "Asia/Dhaka",
                "IN_QUEUE",
                true,
                3,
                "WAITING",
                1,
                2,
                30,
                "Estimated wait (approximate)",
                "Estimated from 2 patient(s) ahead at ~15 min per consultation.",
                10,
                Instant.parse("2026-12-02T03:15:00Z"));

        when(liveQueueClient.fetchLiveQueue(PATIENT_ID, APPOINTMENT_ID))
                .thenReturn(new LiveQueueResult(view, null, 200));

        mvc.perform(get("/appointments/{id}/track", APPOINTMENT_ID))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("#3")))
                .andExpect(content().string(containsString("#1")))
                .andExpect(content().string(containsString("~30 min")))
                .andExpect(content().string(containsString("Estimated wait (approximate)")))
                .andExpect(content().string(containsString("data-poll-seconds=\"10\"")));

        mvc.perform(get("/appointments/{id}/track/status", APPOINTMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownSerial").value(3))
                .andExpect(jsonPath("$.nowServingSerial").value(1))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(30));
    }

    @Test
    void showsAuthorizationErrorWhenAppointmentCannotBeTracked() throws Exception {
        when(liveQueueClient.fetchLiveQueue(PATIENT_ID, APPOINTMENT_ID))
                .thenReturn(new LiveQueueResult(
                        null, "You are not authorized to track another patient's appointment", 403));

        mvc.perform(get("/appointments/{id}/track", APPOINTMENT_ID))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Queue status unavailable")))
                .andExpect(content().string(containsString("not authorized")));

        mvc.perform(get("/appointments/{id}/track/status", APPOINTMENT_ID))
                .andExpect(status().isForbidden());
    }
}
