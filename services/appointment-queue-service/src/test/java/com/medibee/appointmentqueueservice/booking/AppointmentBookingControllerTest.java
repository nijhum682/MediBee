package com.medibee.appointmentqueueservice.booking;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.appointmentqueueservice.availability.web.AvailabilityExceptionHandler;
import com.medibee.appointmentqueueservice.booking.model.AppointmentReferenceDto;
import com.medibee.appointmentqueueservice.booking.model.AppointmentSummaryDto;
import com.medibee.appointmentqueueservice.booking.service.AppointmentBookingService;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.booking.web.AppointmentBookingController;
import com.medibee.appointmentqueueservice.booking.web.PatientIdentityExtractor;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.security.JwtTokenVerifier;
import com.medibee.appointmentqueueservice.security.SecurityProperties;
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

@WebMvcTest(AppointmentBookingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({
    AvailabilityExceptionHandler.class,
    PatientIdentityExtractor.class,
    JwtTokenVerifier.class,
    AppointmentBookingControllerTest.SecurityTestConfig.class
})
@TestPropertySource(properties = {
    "medibee.security.require-jwt=false",
    "medibee.security.jwt-secret=medibee-controller-test-secret-32-bytes!"
})
class AppointmentBookingControllerTest {

    private static final String TEST_SECRET = "medibee-controller-test-secret-32-bytes!";
    private static final Instant FIXED_NOW = Instant.parse("2026-12-01T06:00:00Z");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID OTHER_PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222209");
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
    AppointmentBookingService bookingService;

    @Test
    void rejectsUnauthenticatedBookingRequest() throws Exception {
        mvc.perform(post("/api/v1/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsNonPatientRole() throws Exception {
        mvc.perform(post("/api/v1/appointments")
                        .header("X-Patient-Id", PATIENT_ID.toString())
                        .header("X-User-Role", "DOCTOR")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void authenticatesPatientWithSignedBearerJwtAndRejectsDoctorJwt() throws Exception {
        when(bookingService.createAppointment(eq(PATIENT_ID), any()))
                .thenReturn(sampleSummary(AppointmentStatus.BOOKED));

        String patientJwt = signJwt(PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());
        String doctorJwt = signJwt(DOCTOR_ID.toString(), "DOCTOR", FIXED_NOW.plusSeconds(300).getEpochSecond());

        mvc.perform(post("/api/v1/appointments")
                        .header("Authorization", "Bearer " + patientJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingReference").value("MB-20261202-333333"));

        mvc.perform(post("/api/v1/appointments")
                        .header("Authorization", "Bearer " + doctorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsConflictWhenSlotAlreadyTaken() throws Exception {
        when(bookingService.createAppointment(eq(PATIENT_ID), any()))
                .thenThrow(new SlotConflictException("Selected time slot is already booked"));

        mvc.perform(post("/api/v1/appointments")
                        .header("X-Patient-Id", PATIENT_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void listsPatientHistoryCancelsAndEnforcesReferenceRbac() throws Exception {
        when(bookingService.getMyAppointments(PATIENT_ID))
                .thenReturn(List.of(sampleSummary(AppointmentStatus.BOOKED)));
        when(bookingService.cancelAppointment(PATIENT_ID, APPOINTMENT_ID, "Busy"))
                .thenReturn(sampleSummary(AppointmentStatus.CANCELLED));
        when(bookingService.getAppointmentReference(APPOINTMENT_ID))
                .thenReturn(new AppointmentReferenceDto(
                        APPOINTMENT_ID, "MB-20261202-333333", DOCTOR_ID, PATIENT_ID,
                        LocalDate.of(2026, 12, 2), "09:00", "09:15", "Asia/Dhaka", AppointmentStatus.BOOKED));

        mvc.perform(get("/api/v1/appointments/my")
                        .header("X-Patient-Id", PATIENT_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].appointmentId").value(APPOINTMENT_ID.toString()));

        mvc.perform(post("/api/v1/appointments/{id}/cancel", APPOINTMENT_ID)
                        .header("X-Patient-Id", PATIENT_ID.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"Busy"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        String doctorJwt = signJwt(DOCTOR_ID.toString(), "DOCTOR", FIXED_NOW.plusSeconds(300).getEpochSecond());
        String otherPatientJwt = signJwt(OTHER_PATIENT_ID.toString(), "PATIENT", FIXED_NOW.plusSeconds(300).getEpochSecond());

        mvc.perform(get("/api/v1/appointments/{id}/reference", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + doctorJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(PATIENT_ID.toString()));

        mvc.perform(get("/api/v1/appointments/{id}/reference", APPOINTMENT_ID)
                        .header("Authorization", "Bearer " + otherPatientJwt))
                .andExpect(status().isForbidden());
    }

    private AppointmentSummaryDto sampleSummary(AppointmentStatus status) {
        return new AppointmentSummaryDto(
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
                "Checkup",
                status == AppointmentStatus.CANCELLED ? "Busy" : null,
                Instant.parse("2026-12-01T03:00:00Z"));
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
