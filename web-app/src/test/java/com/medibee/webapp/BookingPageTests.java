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

import com.medibee.webapp.appointments.AvailabilityGatewayClient;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.AvailabilityResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorAvailabilityView;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorsResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.SchedulableDoctorView;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.TimeSlotView;
import com.medibee.webapp.appointments.BookingGatewayClient;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentView;
import com.medibee.webapp.appointments.BookingGatewayClient.AppointmentsResult;
import com.medibee.webapp.appointments.BookingGatewayClient.BookingResult;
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
class BookingPageTests {

    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    private static final UUID PATIENT_ID = UUID.fromString("22222222-2222-4222-8222-222222222201");
    private static final UUID APPOINTMENT_ID = UUID.fromString("33333333-3333-4333-8333-333333333301");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AvailabilityGatewayClient availabilityClient;

    @MockitoBean
    BookingGatewayClient bookingClient;

    @Test
    void rendersBookingWizardAndConfirmsBooking() throws Exception {
        stubAvailability();
        AppointmentView created = sampleAppointment("BOOKED");
        when(bookingClient.createAppointment(eq(PATIENT_ID), any()))
                .thenReturn(new BookingResult(created, null, false));
        when(bookingClient.fetchAppointment(PATIENT_ID, APPOINTMENT_ID))
                .thenReturn(new BookingResult(created, null, false));

        mvc.perform(get("/appointments/book")
                        .param("doctorId", DOCTOR_ID.toString())
                        .param("date", "2026-12-02")
                        .param("selectedSlot", "09:00-09:15"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Search doctor")))
                .andExpect(content().string(containsString("Send Request")));

        mvc.perform(post("/appointments/book")
                        .with(csrf())
                        .param("doctorId", DOCTOR_ID.toString())
                        .param("date", "2026-12-02")
                        .param("startTime", "09:00")
                        .param("reason", "Routine visit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/confirmation/" + APPOINTMENT_ID));

        mvc.perform(get("/appointments/confirmation/{id}", APPOINTMENT_ID))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MB-20261202-333333")))
                .andExpect(content().string(containsString("Awaiting assistant approval")));
    }

    @Test
    void showsConflictMessageWhenConcurrentBookingOccurs() throws Exception {
        stubAvailability();
        when(bookingClient.createAppointment(eq(PATIENT_ID), any()))
                .thenReturn(new BookingResult(null, "Selected time slot is already booked", true));

        mvc.perform(post("/appointments/book")
                        .with(csrf())
                        .param("doctorId", DOCTOR_ID.toString())
                        .param("date", "2026-12-02")
                        .param("startTime", "09:00"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Selected time slot is already booked")));
    }

    @Test
    void rendersMyAppointmentsAndSupportsCancellation() throws Exception {
        when(bookingClient.fetchMyAppointments(PATIENT_ID))
                .thenReturn(new AppointmentsResult(List.of(sampleAppointment("BOOKED")), null));
        when(bookingClient.cancelAppointment(PATIENT_ID, APPOINTMENT_ID, "Change of plans"))
                .thenReturn(new BookingResult(sampleAppointment("CANCELLED"), null, false));

        mvc.perform(get("/appointments/my"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MB-20261202-333333")))
                .andExpect(content().string(containsString("Cancel appointment")));

        mvc.perform(post("/appointments/{id}/cancel", APPOINTMENT_ID)
                        .with(csrf())
                        .param("reason", "Change of plans"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/appointments/my"))
                .andExpect(flash().attributeExists("successMessage"));
    }

    private void stubAvailability() {
        when(availabilityClient.fetchDoctors()).thenReturn(new DoctorsResult(
                List.of(new SchedulableDoctorView(DOCTOR_ID, "Dr. Amina Rahman", "Cardiology", true, 15)),
                null));
        when(availabilityClient.fetchAvailability(eq(DOCTOR_ID), any(LocalDate.class)))
                .thenReturn(new AvailabilityResult(
                        new DoctorAvailabilityView(
                                DOCTOR_ID,
                                "Dr. Amina Rahman",
                                "Cardiology",
                                true,
                                LocalDate.of(2026, 12, 2),
                                "Asia/Dhaka",
                                15,
                                null,
                                List.of(new TimeSlotView("09:00", "09:15", "AVAILABLE", true))),
                        null));
    }

    private AppointmentView sampleAppointment(String status) {
        return new AppointmentView(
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
                "Routine visit",
                "CANCELLED".equals(status) ? "Change of plans" : null,
                Instant.parse("2026-12-01T03:00:00Z"));
    }
}
