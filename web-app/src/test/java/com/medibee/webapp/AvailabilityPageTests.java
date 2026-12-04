package com.medibee.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.medibee.webapp.appointments.AvailabilityGatewayClient;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.AvailabilityResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorAvailabilityView;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.DoctorsResult;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.SchedulableDoctorView;
import com.medibee.webapp.appointments.AvailabilityGatewayClient.TimeSlotView;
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
class AvailabilityPageTests {

    private static final UUID DOCTOR_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AvailabilityGatewayClient gatewayClient;

    @Test
    void rendersAvailableAndDisabledSlots() throws Exception {
        when(gatewayClient.fetchDoctors()).thenReturn(new DoctorsResult(
                List.of(new SchedulableDoctorView(DOCTOR_ID, "Dr. Amina Rahman", "Cardiology", true, 15)),
                null));

        when(gatewayClient.fetchAvailability(eq(DOCTOR_ID), any(LocalDate.class)))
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
                                List.of(
                                        new TimeSlotView("09:00", "09:15", "AVAILABLE", true),
                                        new TimeSlotView("09:15", "09:30", "BOOKED", false))),
                        null));

        mvc.perform(get("/availability").param("doctorId", DOCTOR_ID.toString()).param("date", "2026-12-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. Amina Rahman")))
                .andExpect(content().string(containsString("09:00 – 09:15")))
                .andExpect(content().string(containsString("09:15 – 09:30")))
                .andExpect(content().string(containsString("slot-booked")));
    }

    @Test
    void rendersErrorStateWhenGatewayUnavailable() throws Exception {
        when(gatewayClient.fetchDoctors())
                .thenReturn(new DoctorsResult(List.of(), "Appointment service is currently unavailable via the API Gateway."));

        mvc.perform(get("/availability"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Unable to load slots")))
                .andExpect(content().string(containsString("Appointment service is currently unavailable")));
    }
}
