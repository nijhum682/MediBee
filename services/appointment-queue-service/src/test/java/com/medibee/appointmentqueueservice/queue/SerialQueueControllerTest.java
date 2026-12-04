package com.medibee.appointmentqueueservice.queue;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.appointmentqueueservice.availability.web.AvailabilityExceptionHandler;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.service.SerialQueueService;
import com.medibee.appointmentqueueservice.queue.web.QueueStaffExtractor;
import com.medibee.appointmentqueueservice.queue.web.SerialQueueController;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.JwtTokenVerifier;
import com.medibee.appointmentqueueservice.security.SecurityProperties;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SerialQueueController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({
    AvailabilityExceptionHandler.class,
    QueueStaffExtractor.class,
    JwtTokenVerifier.class,
    SerialQueueControllerTest.SecurityTestConfig.class
})
@TestPropertySource(properties = {
    "medibee.security.require-jwt=false",
    "medibee.security.jwt-secret=medibee-queue-test-secret-key-32-bytes!"
})
class SerialQueueControllerTest {

    private static final String TEST_SECRET = "medibee-queue-test-secret-key-32-bytes!";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T06:00:00Z");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");
    private static final UUID SESSION_ID = UUID.fromString("66666666-6666-4666-8666-666666666601");
    private static final UUID ENTRY_ID = UUID.fromString("77777777-7777-4777-8777-777777777701");

    @TestConfiguration
    @EnableConfigurationProperties(SecurityProperties.class)
    static class SecurityTestConfig {
        @Bean
        Clock testClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    SerialQueueService queueService;

    @Test
    void rejectsUnauthenticatedAndPatientRoleRequests() throws Exception {
        mvc.perform(get("/api/v1/appointments/queues/current"))
                .andExpect(status().isUnauthorized());

        String patientJwt = signJwt(PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());
        mvc.perform(post("/api/v1/appointments/queues/sessions/{id}/call-next", SESSION_ID)
                        .header("Authorization", "Bearer " + patientJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void handlesQueueSessionIssueCallNextSkipAndCompleteWithJwt() throws Exception {
        var assistant = new CallerPrincipal(ASSISTANT_ID, UserRole.ASSISTANT);
        var doctor = new CallerPrincipal(DOCTOR_ID, UserRole.DOCTOR);
        LocalDate date = LocalDate.of(2026, 12, 2);

        String assistantJwt = signJwt(ASSISTANT_ID.toString(), "ASSISTANT", FIXED_NOW.plusSeconds(300).getEpochSecond());
        String doctorJwt = signJwt(DOCTOR_ID.toString(), "DOCTOR", FIXED_NOW.plusSeconds(300).getEpochSecond());

        when(queueService.createOrOpenSession(eq(assistant), eq(null), eq(date)))
                .thenReturn(new QueueBoardResponse(
                        SESSION_ID, DOCTOR_ID, "Dr. Amina Rahman", "Cardiology", date,
                        true, "OPEN", 1, null, List.of(), List.of(), List.of()));
        when(queueService.issueSerial(eq(assistant), eq(APPOINTMENT_ID)))
                .thenReturn(sampleEntry(QueueEntryStatus.WAITING));
        when(queueService.callNext(eq(doctor), eq(SESSION_ID)))
                .thenReturn(sampleEntry(QueueEntryStatus.SERVING));
        when(queueService.skipEntry(eq(assistant), eq(ENTRY_ID), eq("Absent")))
                .thenReturn(sampleEntry(QueueEntryStatus.SKIPPED));
        when(queueService.completeEntry(eq(doctor), eq(ENTRY_ID), eq(null)))
                .thenReturn(sampleEntry(QueueEntryStatus.COMPLETED));

        mvc.perform(post("/api/v1/appointments/queues/sessions")
                        .header("Authorization", "Bearer " + assistantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"2026-12-02"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(SESSION_ID.toString()));

        mvc.perform(post("/api/v1/appointments/{id}/queue", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + assistantJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.serialNumber").value(1));

        mvc.perform(post("/api/v1/appointments/queues/sessions/{id}/call-next", SESSION_ID)
                        .header("Authorization", "Bearer " + doctorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SERVING"));

        mvc.perform(post("/api/v1/appointments/queues/entries/{id}/skip", ENTRY_ID)
                        .header("Authorization", "Bearer " + assistantJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Absent"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"));

        mvc.perform(post("/api/v1/appointments/queues/entries/{id}/complete", ENTRY_ID)
                        .header("Authorization", "Bearer " + doctorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void returnsForbiddenWhenAnotherDoctorsAssistantAttemptsChange() throws Exception {
        var assistant = new CallerPrincipal(ASSISTANT_ID, UserRole.ASSISTANT);
        String assistantJwt = signJwt(ASSISTANT_ID.toString(), "ASSISTANT", FIXED_NOW.plusSeconds(300).getEpochSecond());

        when(queueService.callNext(eq(assistant), eq(SESSION_ID)))
                .thenThrow(new ForbiddenBookingException("Another doctor's assistant cannot change this queue"));

        mvc.perform(post("/api/v1/appointments/queues/sessions/{id}/call-next", SESSION_ID)
                        .header("Authorization", "Bearer " + assistantJwt))
                .andExpect(status().isForbidden());
    }

    private QueueEntryDto sampleEntry(QueueEntryStatus status) {
        return new QueueEntryDto(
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
                status == QueueEntryStatus.SERVING ? FIXED_NOW : null,
                status == QueueEntryStatus.COMPLETED ? FIXED_NOW : null);
    }

    private String signJwt(String subject, String role, long expEpochSeconds) throws Exception {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        String header = encoder.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = encoder.encodeToString(
                String.format("{\"sub\":\"%s\",\"role\":\"%s\",\"exp\":%d}", subject, role, expEpochSeconds)
                        .getBytes(StandardCharsets.UTF_8));
        String signingInput = header + "." + payload;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return signingInput + "." + encoder.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
    }
}
