package com.medibee.identitystaffservice.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class DoctorAssignmentTests {

    @TempDir
    static Path tempDocsDir;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("medibee.storage.staff-docs-dir", () -> tempDocsDir.toString());
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private UUID createStaffViaAdmin(
            String adminToken,
            String fullName,
            String email,
            String role,
            String bmdcNumber,
            String status) throws Exception {
        String payload = objectMapper.writeValueAsString(new CreateStaffPayload(
                fullName,
                email,
                "+8801711888000",
                "StrongPass123",
                role,
                bmdcNumber,
                role.equals("DOCTOR") ? "Medicine" : null,
                role.equals("ASSISTANT") ? "OPD Desk" : null,
                status,
                "Test seed"));
        MvcResult result = mvc.perform(post("/api/v1/identity/admin/staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(
                objectMapper.readTree(result.getResponse().getContentAsString())
                        .get("account")
                        .get("id")
                        .asText());
    }

    @Test
    void onlyAdminCanManageDoctorAssignments() throws Exception {
        mvc.perform(get("/api/v1/identity/admin/assignments/overview"))
                .andExpect(status().isUnauthorized());

        String doctorToken = loginAndGetToken("doctor@medibee.local", "MediBee123!");
        String assistantToken = loginAndGetToken("assistant@medibee.local", "MediBee123!");
        String patientToken = loginAndGetToken("patient@medibee.local", "MediBee123!");

        for (String token : new String[]{doctorToken, assistantToken, patientToken}) {
            mvc.perform(get("/api/v1/identity/admin/assignments/overview")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", UUID.randomUUID())
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assistantId\":\"" + UUID.randomUUID() + "\"}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void assignReassignUnassignLifecycleAndLookupForMembers2And3() throws Exception {
        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        UUID docId = createStaffViaAdmin(
                adminToken, "Dr. Lifecycle", "doc.lifecycle@medibee.org", "DOCTOR", "BMDC-LC-1", "ACTIVE");
        UUID pendingDocId = createStaffViaAdmin(
                adminToken, "Dr. Pending LC", "doc.pending.lc@medibee.org", "DOCTOR", "BMDC-LC-2", "PENDING");
        UUID asst1Id = createStaffViaAdmin(
                adminToken, "Asst One", "asst1.lc@medibee.org", "ASSISTANT", null, "ACTIVE");
        UUID asst2Id = createStaffViaAdmin(
                adminToken, "Asst Two", "asst2.lc@medibee.org", "ASSISTANT", null, "ACTIVE");
        UUID pendingAsstId = createStaffViaAdmin(
                adminToken, "Asst Pending", "asst.pending.lc@medibee.org", "ASSISTANT", null, "PENDING");

        // Eligible assistants must include ACTIVE unassigned assistants, and exclude PENDING
        MvcResult eligibleBefore = mvc.perform(get("/api/v1/identity/admin/assignments/eligible-assistants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        List<String> eligibleIdsBefore = new ArrayList<>();
        for (JsonNode node : objectMapper.readTree(eligibleBefore.getResponse().getContentAsString())) {
            eligibleIdsBefore.add(node.get("id").asText());
        }
        assertThat(eligibleIdsBefore).contains(asst1Id.toString(), asst2Id.toString());
        assertThat(eligibleIdsBefore).doesNotContain(pendingAsstId.toString());

        // Cannot assign pending assistant or to pending doctor
        mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantId\":\"" + pendingAsstId + "\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", pendingDocId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantId\":\"" + asst1Id + "\"}"))
                .andExpect(status().isBadRequest());

        // Assign asst1 to doc
        mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantId\":\"" + asst1Id + "\",\"note\":\"Morning shift\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorId").value(docId.toString()))
                .andExpect(jsonPath("$.assistantId").value(asst1Id.toString()))
                .andExpect(jsonPath("$.active").value(true));

        // Lookup endpoints for Members 2 and 3
        mvc.perform(get("/api/v1/identity/assignments/doctors/{doctorId}", docId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantId").value(asst1Id.toString()))
                .andExpect(jsonPath("$.assistantName").value("Asst One"));

        mvc.perform(get("/api/v1/identity/assignments/assistants/{assistantId}", asst1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorId").value(docId.toString()))
                .andExpect(jsonPath("$.doctorName").value("Dr. Lifecycle"));

        // Self lookup for doctor and assistant
        String docToken = loginAndGetToken("doc.lifecycle@medibee.org", "StrongPass123");
        String asst1Token = loginAndGetToken("asst1.lc@medibee.org", "StrongPass123");

        mvc.perform(get("/api/v1/identity/staff/me/assignment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + docToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantId").value(asst1Id.toString()));

        mvc.perform(get("/api/v1/identity/staff/me/assignment")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + asst1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.doctorId").value(docId.toString()));

        // Assigned assistant is no longer in eligible-assistants
        MvcResult eligibleAfterAssign = mvc.perform(get("/api/v1/identity/admin/assignments/eligible-assistants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        List<String> eligibleIdsAfterAssign = new ArrayList<>();
        for (JsonNode node : objectMapper.readTree(eligibleAfterAssign.getResponse().getContentAsString())) {
            eligibleIdsAfterAssign.add(node.get("id").asText());
        }
        assertThat(eligibleIdsAfterAssign).doesNotContain(asst1Id.toString());
        assertThat(eligibleIdsAfterAssign).contains(asst2Id.toString());

        // Reassign doc to asst2
        mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assistantId\":\"" + asst2Id + "\",\"note\":\"Reassigned to Asst Two\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantId").value(asst2Id.toString()))
                .andExpect(jsonPath("$.active").value(true));

        // asst1 is now unassigned (404 on lookup) and eligible again
        mvc.perform(get("/api/v1/identity/assignments/assistants/{assistantId}", asst1Id))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/identity/assignments/doctors/{doctorId}", docId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantId").value(asst2Id.toString()));

        // Unassign doc
        mvc.perform(delete("/api/v1/identity/admin/doctors/{id}/assignment", docId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mvc.perform(get("/api/v1/identity/assignments/doctors/{doctorId}", docId))
                .andExpect(status().isNotFound());
    }

    @Test
    void concurrentAssignmentCannotCreateDuplicateAssistantOrDoctorAssignments() throws Exception {
        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        UUID docA = createStaffViaAdmin(
                adminToken, "Dr. Race A", "doc.race.a@medibee.org", "DOCTOR", "BMDC-RC-1", "ACTIVE");
        UUID docB = createStaffViaAdmin(
                adminToken, "Dr. Race B", "doc.race.b@medibee.org", "DOCTOR", "BMDC-RC-2", "ACTIVE");
        UUID sharedAssistant = createStaffViaAdmin(
                adminToken, "Shared Asst", "shared.asst@medibee.org", "ASSISTANT", null, "ACTIVE");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Integer> assignToDocA = () -> {
            ready.countDown();
            start.await();
            return mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", docA)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assistantId\":\"" + sharedAssistant + "\"}"))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Callable<Integer> assignToDocB = () -> {
            ready.countDown();
            start.await();
            return mvc.perform(put("/api/v1/identity/admin/doctors/{id}/assignment", docB)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"assistantId\":\"" + sharedAssistant + "\"}"))
                    .andReturn()
                    .getResponse()
                    .getStatus();
        };

        Future<Integer> f1 = pool.submit(assignToDocA);
        Future<Integer> f2 = pool.submit(assignToDocB);
        ready.await();
        start.countDown();

        int s1 = f1.get();
        int s2 = f2.get();
        pool.shutdown();

        assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(200, 409);

        MvcResult activeList = mvc.perform(get("/api/v1/identity/assignments"))
                .andExpect(status().isOk())
                .andReturn();
        int countForSharedAssistant = 0;
        for (JsonNode node : objectMapper.readTree(activeList.getResponse().getContentAsString())) {
            if (sharedAssistant.toString().equals(node.get("assistantId").asText())) {
                countForSharedAssistant++;
            }
        }
        assertThat(countForSharedAssistant).isEqualTo(1);
    }

    private record CreateStaffPayload(
            String fullName,
            String email,
            String phone,
            String password,
            String role,
            String bmdcNumber,
            String specialization,
            String department,
            String status,
            String note) {
    }
}
