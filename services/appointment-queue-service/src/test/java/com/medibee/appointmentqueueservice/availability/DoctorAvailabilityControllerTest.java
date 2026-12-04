package com.medibee.appointmentqueueservice.availability;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.appointmentqueueservice.availability.model.DoctorAvailabilityResponse;
import com.medibee.appointmentqueueservice.availability.model.SlotStatus;
import com.medibee.appointmentqueueservice.availability.model.TimeSlotDto;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import com.medibee.appointmentqueueservice.availability.service.DoctorNotFoundException;
import com.medibee.appointmentqueueservice.availability.service.InvalidAvailabilityRequestException;
import com.medibee.appointmentqueueservice.availability.web.AvailabilityExceptionHandler;
import com.medibee.appointmentqueueservice.availability.web.DoctorAvailabilityController;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DoctorAvailabilityController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(AvailabilityExceptionHandler.class)
class DoctorAvailabilityControllerTest {

    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DoctorAvailabilityService availabilityService;

    @Test
    void returnsCalculatedAvailabilityPayload() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 2);
        var slots = List.of(
                new TimeSlotDto(
                        "09:00",
                        "09:15",
                        OffsetDateTime.parse("2026-12-02T09:00:00+06:00"),
                        OffsetDateTime.parse("2026-12-02T09:15:00+06:00"),
                        SlotStatus.AVAILABLE,
                        true),
                new TimeSlotDto(
                        "09:15",
                        "09:30",
                        OffsetDateTime.parse("2026-12-02T09:15:00+06:00"),
                        OffsetDateTime.parse("2026-12-02T09:30:00+06:00"),
                        SlotStatus.BOOKED,
                        false));

        when(availabilityService.getAvailability(eq(DOCTOR_ID), eq(date)))
                .thenReturn(new DoctorAvailabilityResponse(
                        DOCTOR_ID,
                        "Dr. Amina Rahman",
                        "Cardiology",
                        true,
                        date,
                        "Asia/Dhaka",
                        15,
                        null,
                        slots));

        mvc.perform(get("/api/v1/appointments/doctors/{id}/availability", DOCTOR_ID)
                        .param("date", "2026-12-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorName").value("Dr. Amina Rahman"))
                .andExpect(jsonPath("$.timeZone").value("Asia/Dhaka"))
                .andExpect(jsonPath("$.slots[0].selectable").value(true))
                .andExpect(jsonPath("$.slots[1].status").value("BOOKED"))
                .andExpect(jsonPath("$.slots[1].selectable").value(false));
    }

    @Test
    void returnsBadRequestForPastDate() throws Exception {
        LocalDate pastDate = LocalDate.of(2026, 11, 1);
        when(availabilityService.getAvailability(eq(DOCTOR_ID), eq(pastDate)))
                .thenThrow(new InvalidAvailabilityRequestException("Availability cannot be requested for a past date"));

        mvc.perform(get("/api/v1/appointments/doctors/{id}/availability", DOCTOR_ID)
                        .param("date", "2026-11-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Availability cannot be requested for a past date"));
    }

    @Test
    void returnsBadRequestForMalformedDoctorUuid() throws Exception {
        mvc.perform(get("/api/v1/appointments/doctors/not-a-uuid/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void returnsNotFoundForUnknownDoctor() throws Exception {
        when(availabilityService.getAvailability(eq(DOCTOR_ID), eq(null)))
                .thenThrow(new DoctorNotFoundException("Doctor not found"));

        mvc.perform(get("/api/v1/appointments/doctors/{id}/availability", DOCTOR_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
