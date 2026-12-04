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

import com.medibee.webapp.appointments.CheckInGatewayClient.CheckInAppointmentView;
import com.medibee.webapp.appointments.QueueGatewayClient;
import com.medibee.webapp.appointments.QueueGatewayClient.BoardResult;
import com.medibee.webapp.appointments.QueueGatewayClient.EntryActionResult;
import com.medibee.webapp.appointments.QueueGatewayClient.QueueBoardView;
import com.medibee.webapp.appointments.QueueGatewayClient.QueueEntryView;
import com.medibee.webapp.appointments.QueueGatewayClient.QueueEventView;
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
class QueuePageTests {

    private static final UUID ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");
    private static final UUID SESSION_ID = UUID.fromString("66666666-6666-4666-8666-666666666601");
    private static final UUID ENTRY_ID = UUID.fromString("77777777-7777-4777-8777-777777777701");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    QueueGatewayClient queueClient;

    @Test
    void rendersQueueControlsAndAuditableEvents() throws Exception {
        QueueEntryView serving = sampleEntry("SERVING");
        QueueBoardView board = new QueueBoardView(
                SESSION_ID,
                DOCTOR_ID,
                "Dr. Amina Rahman",
                "Cardiology",
                LocalDate.of(2026, 12, 2),
                true,
                "OPEN",
                2,
                serving,
                List.of(serving),
                List.of(new CheckInAppointmentView(
                        APPOINTMENT_ID, "MB-20261202-444444", DOCTOR_ID, "Dr. Amina Rahman", "Cardiology",
                        PATIENT_ID, LocalDate.of(2026, 12, 2), "09:15", "09:30", "Asia/Dhaka",
                        "CHECKED_IN", "Follow-up", Instant.now(), ASSISTANT_ID)),
                List.of(new QueueEventView(
                        UUID.randomUUID(), SESSION_ID, ENTRY_ID, APPOINTMENT_ID, 1,
                        "CALLED_NEXT", ASSISTANT_ID, "ASSISTANT", "Called serial #1", Instant.now())));

        when(queueClient.fetchCurrentBoard(eq(ASSISTANT_ID), eq("ASSISTANT"), any(LocalDate.class)))
                .thenReturn(new BoardResult(board, null));

        mvc.perform(get("/appointments/queue").param("date", "2026-12-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Serial #1")))
                .andExpect(content().string(containsString("Complete consultation")))
                .andExpect(content().string(containsString("Issue serial")))
                .andExpect(content().string(containsString("CALLED_NEXT")));
    }

    @Test
    void handlesCallNextSkipAndCompleteActions() throws Exception {
        when(queueClient.callNext(ASSISTANT_ID, "ASSISTANT", SESSION_ID))
                .thenReturn(new EntryActionResult(sampleEntry("SERVING"), null));
        when(queueClient.skipEntry(ASSISTANT_ID, "ASSISTANT", ENTRY_ID, "Absent"))
                .thenReturn(new EntryActionResult(sampleEntry("SKIPPED"), null));
        when(queueClient.completeEntry(ASSISTANT_ID, "ASSISTANT", ENTRY_ID, null))
                .thenReturn(new EntryActionResult(sampleEntry("COMPLETED"), null));

        mvc.perform(post("/appointments/queue/sessions/{id}/call-next", SESSION_ID)
                        .with(csrf())
                        .param("date", "2026-12-02"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/queue?date=2026-12-02"))
                .andExpect(flash().attributeExists("successMessage"));

        mvc.perform(post("/appointments/queue/entries/{id}/skip", ENTRY_ID)
                        .with(csrf())
                        .param("reason", "Absent")
                        .param("date", "2026-12-02"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/queue?date=2026-12-02"))
                .andExpect(flash().attributeExists("successMessage"));

        mvc.perform(post("/appointments/queue/entries/{id}/complete", ENTRY_ID)
                        .with(csrf())
                        .param("date", "2026-12-02"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/queue?date=2026-12-02"))
                .andExpect(flash().attributeExists("successMessage"));
    }

    private QueueEntryView sampleEntry(String status) {
        return new QueueEntryView(
                ENTRY_ID,
                SESSION_ID,
                APPOINTMENT_ID,
                "MB-20261202-333333",
                DOCTOR_ID,
                PATIENT_ID,
                1,
                status,
                "09:00",
                "09:15",
                Instant.now(),
                "COMPLETED".equals(status) ? Instant.now() : null);
    }
}
