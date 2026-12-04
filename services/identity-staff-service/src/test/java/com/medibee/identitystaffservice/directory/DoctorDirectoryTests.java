package com.medibee.identitystaffservice.directory;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class DoctorDirectoryTests {

    private static final UUID ACTIVE_DOCTOR_ID = UUID.nameUUIDFromBytes("doctor@medibee.local".getBytes());
    private static final UUID PENDING_DOCTOR_ID = UUID.nameUUIDFromBytes("pending@medibee.local".getBytes());

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void guestCanSearchActiveDoctorsAndPendingDoctorsAreHidden() throws Exception {
        mvc.perform(get("/api/v1/identity/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Internal Medicine")));

        mvc.perform(get("/api/v1/identity/doctors").param("q", "Nusrat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ACTIVE_DOCTOR_ID.toString()))
                .andExpect(jsonPath("$[0].fullName").value("Dr. Nusrat Jahan"))
                .andExpect(jsonPath("$[*].id", not(hasItem(PENDING_DOCTOR_ID.toString()))));

        mvc.perform(get("/api/v1/identity/doctors/{id}", ACTIVE_DOCTOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Dr. Nusrat Jahan"))
                .andExpect(jsonPath("$.schedules").isArray());

        mvc.perform(get("/api/v1/identity/doctors/{id}", PENDING_DOCTOR_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void exposesDoctorStatusAndScheduleApisForAppointmentService() throws Exception {
        mvc.perform(get("/api/v1/identity/doctors/{id}/status", ACTIVE_DOCTOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorId").value(ACTIVE_DOCTOR_ID.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.bookable").value(true));

        mvc.perform(get("/api/v1/identity/doctors/{id}/status", PENDING_DOCTOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.bookable").value(false));

        mvc.perform(get("/api/v1/identity/doctors/{id}/schedules", ACTIVE_DOCTOR_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.schedules").isNotEmpty());

        mvc.perform(get("/api/v1/identity/doctors/{id}/schedules", PENDING_DOCTOR_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void publicBmdcVisibilityFollowsHospitalPolicy() throws Exception {
        String adminToken = login("admin@medibee.local", "MediBee123!");

        try {
            mvc.perform(put("/api/v1/identity/admin/directory/policy")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"bmdcVisibility\":\"MASKED\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bmdcVisibility").value("MASKED"));

            mvc.perform(get("/api/v1/identity/doctors/{id}", ACTIVE_DOCTOR_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bmdcVisible").value(true))
                    .andExpect(jsonPath("$.bmdcDisplay").value("BMDC-••••-1024"));

            mvc.perform(put("/api/v1/identity/admin/directory/policy")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"bmdcVisibility\":\"HIDDEN\"}"))
                    .andExpect(status().isOk());

            mvc.perform(get("/api/v1/identity/doctors/{id}", ACTIVE_DOCTOR_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bmdcVisible").value(false))
                    .andExpect(jsonPath("$.bmdcDisplay").value(nullValue()));
        } finally {
            mvc.perform(put("/api/v1/identity/admin/directory/policy")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"bmdcVisibility\":\"SHOW_PUBLIC\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void doctorCanManageOwnProfileAndSchedulesWithOverlapValidation() throws Exception {
        String doctorToken = login("doctor@medibee.local", "MediBee123!");

        mvc.perform(post("/api/v1/identity/admin/departments")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Dept\",\"code\":\"TEST\"}"))
                .andExpect(status().isForbidden());

        MvcResult createdSlot = mvc.perform(post("/api/v1/identity/staff/me/schedules")
                        .header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "dayOfWeek": "FRIDAY",
                                  "startTime": "10:00",
                                  "endTime": "12:00",
                                  "slotDurationMinutes": 20,
                                  "maxPatients": 6,
                                  "room": "Room 305"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dayOfWeek").value("FRIDAY"))
                .andReturn();

        UUID slotId = UUID.fromString(objectMapper.readTree(createdSlot.getResponse().getContentAsString()).get("id").asText());

        try {
            mvc.perform(post("/api/v1/identity/staff/me/schedules")
                            .header("Authorization", "Bearer " + doctorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "dayOfWeek": "FRIDAY",
                                      "startTime": "11:00",
                                      "endTime": "13:00",
                                      "slotDurationMinutes": 20,
                                      "maxPatients": 6,
                                      "room": "Room 305"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("overlaps")));

            mvc.perform(patch("/api/v1/identity/staff/me/schedules/{slotId}/toggle", slotId)
                            .header("Authorization", "Bearer " + doctorToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.active").value(false));
        } finally {
            mvc.perform(delete("/api/v1/identity/staff/me/schedules/{slotId}", slotId)
                            .header("Authorization", "Bearer " + doctorToken))
                    .andExpect(status().isNoContent());
        }
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("accessToken").asText();
    }
}
