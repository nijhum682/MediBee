package com.medibee.appointmentqueueservice.checkin;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.appointmentqueueservice.availability.web.AvailabilityExceptionHandler;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.checkin.web.PatientCheckInController;
import com.medibee.appointmentqueueservice.checkin.web.StaffIdentityExtractor;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PatientCheckInController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({
    AvailabilityExceptionHandler.class,
    StaffIdentityExtractor.class,
    JwtTokenVerifier.class,
    PatientCheckInControllerTest.SecurityTestConfig.class
})
@TestPropertySource(properties = {
    "medibee.security.require-jwt=false",
    "medibee.security.jwt-secret=medibee-checkin-test-secret-key-32bytes"
})
class PatientCheckInControllerTest {

    private static final String TEST_SECRET = "medibee-checkin-test-secret-key-32bytes";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T06:00:00Z");
    private static final UUID ASSISTANT_ID = UUID.fromString("44444444-4444-4444-8444-444444444401");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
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
    PatientCheckInService checkInService;

    @Test
    void rejectsUnauthenticatedAndPatientRoleRequests() throws Exception {
        mvc.perform(post("/api/v1/appointments/{id}/check-in", APPOINTMENT_ID))
                .andExpect(status().isUnauthorized());

        String patientJwt = signJwt(PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());
        mvc.perform(post("/api/v1/appointments/{id}/check-in", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + patientJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void searchesAndChecksInWithSignedAssistantJwt() throws Exception {
        var staff = new CallerPrincipal(ASSISTANT_ID, UserRole.ASSISTANT);
        LocalDate date = LocalDate.of(2026, 12, 2);

        when(checkInService.searchAppointments(eq(staff), eq(date), eq(null), eq("MB-20261202")))
                .thenReturn(List.of(sampleDto(AppointmentStatus.BOOKED, null)));
        when(checkInService.checkIn(eq(staff), eq(APPOINTMENT_ID)))
                .thenReturn(sampleDto(AppointmentStatus.CHECKED_IN, FIXED_NOW));

        String assistantJwt = signJwt(ASSISTANT_ID.toString(), "ASSISTANT", FIXED_NOW.plusSeconds(300).getEpochSecond());

        mvc.perform(get("/api/v1/appointments/check-in/search")
                        .header("Authorization", "Bearer " + assistantJwt)
                        .param("date", "2026-12-02")
                        .param("query", "MB-20261202"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookingReference").value("MB-20261202-333333"));

        mvc.perform(post("/api/v1/appointments/{id}/check-in", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + assistantJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_IN"))
                .andExpect(jsonPath("$.checkedInBy").value(ASSISTANT_ID.toString()));
    }

    @Test
    void returnsForbiddenOrConflictOnInvalidCheckIn() throws Exception {
        var staff = new CallerPrincipal(ASSISTANT_ID, UserRole.ASSISTANT);
        String assistantJwt = signJwt(ASSISTANT_ID.toString(), "ASSISTANT", FIXED_NOW.plusSeconds(300).getEpochSecond());

        when(checkInService.checkIn(eq(staff), eq(APPOINTMENT_ID)))
                .thenThrow(new ForbiddenBookingException("Not assigned to this doctor"))
                .thenThrow(new SlotConflictException("Appointment is already checked in"));

        mvc.perform(post("/api/v1/appointments/{id}/check-in", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + assistantJwt))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/appointments/{id}/check-in", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + assistantJwt))
                .andExpect(status().isConflict());
    }

    private CheckInAppointmentDto sampleDto(AppointmentStatus status, Instant checkedInAt) {
        return new CheckInAppointmentDto(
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
