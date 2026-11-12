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
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AppointmentBookingController.class)
@Import({AvailabilityExceptionHandler.class, PatientIdentityExtractor.class})
class AppointmentBookingControllerTest {

    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");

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
    void createsAppointmentForAuthenticatedPatient() throws Exception {
        when(bookingService.createAppointment(eq(PATIENT_ID), any()))
                .thenReturn(sampleSummary(AppointmentStatus.BOOKED));

        mvc.perform(post("/api/v1/appointments")
                        .header("X-Patient-Id", PATIENT_ID.toString())
                        .header("X-User-Role", "PATIENT")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"doctorId":"11111111-1111-4111-8111-111111111101","date":"2026-12-02","startTime":"09:00","reason":"Checkup"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingReference").value("MB-20261202-333333"))
                .andExpect(jsonPath("$.status").value("BOOKED"));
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
    void listsPatientHistoryAndCancelsAndExposesReference() throws Exception {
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

        mvc.perform(get("/api/v1/appointments/{id}/reference", APPOINTMENT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(PATIENT_ID.toString()))
                .andExpect(jsonPath("$.status").value("BOOKED"));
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
}
