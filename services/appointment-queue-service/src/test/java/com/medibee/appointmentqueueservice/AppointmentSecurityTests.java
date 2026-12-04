package com.medibee.appointmentqueueservice;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AppointmentSecurityTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void statusAndHealthArePublicWhileProtectedRoutesRequireJwt() throws Exception {
        mvc.perform(get("/api/v1/appointments/status")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/appointments/protected")).andExpect(status().isUnauthorized());
    }
}
