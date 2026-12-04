package com.medibee.appointmentqueueservice.queue;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.appointmentqueueservice.availability.web.AvailabilityExceptionHandler;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.web.PatientIdentityExtractor;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.queue.model.LiveQueueStatusDto;
import com.medibee.appointmentqueueservice.queue.service.LiveQueueTrackingService;
import com.medibee.appointmentqueueservice.queue.web.LiveQueueTrackingController;
import com.medibee.appointmentqueueservice.security.JwtTokenVerifier;
import com.medibee.appointmentqueueservice.security.SecurityProperties;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LiveQueueTrackingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({
    AvailabilityExceptionHandler.class,
    PatientIdentityExtractor.class,
    JwtTokenVerifier.class,
    LiveQueueTrackingControllerTest.SecurityTestConfig.class
})
@TestPropertySource(properties = {
    "medibee.security.require-jwt=false",
    "medibee.security.jwt-secret=medibee-live-queue-test-secret-32-bytes!"
})
class LiveQueueTrackingControllerTest {

    private static final String TEST_SECRET = "medibee-live-queue-test-secret-32-bytes!";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T06:00:00Z");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID OTHER_PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222209");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");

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
    LiveQueueTrackingService trackingService;

    @Test
    void rejectsUnauthenticatedAndNonPatientCallers() throws Exception {
        mvc.perform(get("/api/v1/appointments/{id}/live-queue", APPOINTMENT_ID))
                .andExpect(status().isUnauthorized());

        String doctorJwt = signJwt(DOCTOR_ID.toString(), "DOCTOR", FIXED_NOW.plusSeconds(300).getEpochSecond());
        mvc.perform(get("/api/v1/appointments/{id}/live-queue", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + doctorJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsLiveQueueProgressForAuthorizedPatientAndRejectsOtherPatient() throws Exception {
        String patientJwt = signJwt(PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());
        String otherJwt = signJwt(OTHER_PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());

        when(trackingService.getLiveQueueStatus(PATIENT_ID, APPOINTMENT_ID))
                .thenReturn(new LiveQueueStatusDto(
                        APPOINTMENT_ID,
                        "MB-20261202-333333",
                        DOCTOR_ID,
                        "Dr. Amina Rahman",
                        "Cardiology",
                        LocalDate.of(2026, 12, 2),
                        "09:30",
                        "09:45",
                        "Asia/Dhaka",
                        AppointmentStatus.IN_QUEUE,
                        true,
                        3,
                        "WAITING",
                        1,
                        2,
                        30,
                        "Estimated wait (approximate)",
                        "Estimated from 2 patient(s) ahead at ~15 min per consultation.",
                        10,
                        FIXED_NOW));

        when(trackingService.getLiveQueueStatus(OTHER_PATIENT_ID, APPOINTMENT_ID))
                .thenThrow(new ForbiddenBookingException("You are not authorized to track another patient's appointment"));

        mvc.perform(get("/api/v1/appointments/{id}/live-queue", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + patientJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownSerial").value(3))
                .andExpect(jsonPath("$.nowServingSerial").value(1))
                .andExpect(jsonPath("$.peopleAhead").value(2))
                .andExpect(jsonPath("$.estimatedWaitMinutes").value(30))
                .andExpect(jsonPath("$.estimateLabel").value("Estimated wait (approximate)"))
                .andExpect(jsonPath("$.pollingIntervalSeconds").value(10));

        mvc.perform(get("/api/v1/appointments/{id}/live-queue", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isForbidden());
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
