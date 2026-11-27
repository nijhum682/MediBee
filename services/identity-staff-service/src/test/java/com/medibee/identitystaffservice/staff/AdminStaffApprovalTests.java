package com.medibee.identitystaffservice.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AdminStaffApprovalTests {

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
                        .content(objectMapper.writeValueAsString(
                                new LoginPayload(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void onlyAdminCanAccessStaffApprovalAndAuditEndpoints() throws Exception {
        mvc.perform(get("/api/v1/identity/admin/staff"))
                .andExpect(status().isUnauthorized());

        String doctorToken = loginAndGetToken("doctor@medibee.local", "MediBee123!");
        String patientToken = loginAndGetToken("patient@medibee.local", "MediBee123!");
        String assistantToken = loginAndGetToken("assistant@medibee.local", "MediBee123!");

        for (String token : new String[]{doctorToken, patientToken, assistantToken}) {
            mvc.perform(get("/api/v1/identity/admin/staff")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/v1/identity/admin/audit-logs")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/v1/identity/admin/staff")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void adminCanApprovePendingDoctorEnablingLoginAndRecordingAudit() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents", "bmdc.pdf", "application/pdf", "%PDF-1.4 cert".getBytes());

        MvcResult regResult = mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc)
                        .param("fullName", "Dr. Approval Flow")
                        .param("email", "approval.doctor@medibee.org")
                        .param("phone", "+8801711990001")
                        .param("password", "StrongPass123")
                        .param("bmdcNumber", "BMDC-APP-01")
                        .param("specialization", "Neurology"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        UUID staffId = UUID.fromString(
                objectMapper.readTree(regResult.getResponse().getContentAsString()).get("id").asText());

        // Cannot log in before admin approval
        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"approval.doctor@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING"));

        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        // Admin approves
        mvc.perform(post("/api/v1/identity/admin/staff/{id}/approve", staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"BMDC-APP-01 verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("ACTIVE"))
                .andExpect(jsonPath("$.auditLogs[0].action").value("APPROVED"))
                .andExpect(jsonPath("$.auditLogs[0].previousStatus").value("PENDING"))
                .andExpect(jsonPath("$.auditLogs[0].newStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.auditLogs[0].actorEmail").value("admin@medibee.local"))
                .andExpect(jsonPath("$.auditLogs[0].reason").value("BMDC-APP-01 verified"));

        // Now doctor can log in
        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"approval.doctor@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.role").value("DOCTOR"))
                .andExpect(jsonPath("$.account.status").value("ACTIVE"));
    }

    @Test
    void adminCanRejectPendingStaffWithReasonAndManageSuspendReactivate() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents", "id.png", "image/png", "png-bytes".getBytes());

        MvcResult regResult = mvc.perform(multipart("/api/v1/identity/staff/assistants/register")
                        .file(doc)
                        .param("fullName", "Reject Target")
                        .param("email", "reject.assistant@medibee.org")
                        .param("phone", "+8801811990002")
                        .param("password", "StrongPass123")
                        .param("department", "Radiology"))
                .andExpect(status().isCreated())
                .andReturn();

        UUID staffId = UUID.fromString(
                objectMapper.readTree(regResult.getResponse().getContentAsString()).get("id").asText());
        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        // Reject without reason fails
        mvc.perform(post("/api/v1/identity/admin/staff/{id}/reject", staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        // Reject with reason succeeds
        mvc.perform(post("/api/v1/identity/admin/staff/{id}/reject", staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Unreadable ID card\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("REJECTED"))
                .andExpect(jsonPath("$.auditLogs[0].action").value("REJECTED"))
                .andExpect(jsonPath("$.auditLogs[0].reason").value("Unreadable ID card"));

        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reject.assistant@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_REJECTED"));

        // Admin reactivates -> suspends -> reactivates
        mvc.perform(patch("/api/v1/identity/admin/staff/{id}/status", staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\",\"reason\":\"Clear ID submitted\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("ACTIVE"));

        mvc.perform(patch("/api/v1/identity/admin/staff/{id}/status", staffId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\",\"reason\":\"Leave of absence\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.auditLogs[0].action").value("SUSPENDED"));

        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reject.assistant@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void adminCanCreateStaffAccountDirectlyAndAuditLogIsRecorded() throws Exception {
        String adminToken = loginAndGetToken("admin@medibee.local", "MediBee123!");

        MvcResult created = mvc.perform(post("/api/v1/identity/admin/staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Dr. Admin Created",
                                  "email": "admin.created.doc@medibee.org",
                                  "phone": "+8801711887766",
                                  "password": "StrongPass123",
                                  "role": "DOCTOR",
                                  "bmdcNumber": "BMDC-ADM-77",
                                  "specialization": "Pediatrics",
                                  "status": "ACTIVE",
                                  "note": "Direct hospital hire"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.account.status").value("ACTIVE"))
                .andExpect(jsonPath("$.account.bmdcNumber").value("BMDC-ADM-77"))
                .andExpect(jsonPath("$.auditLogs[0].action").value("CREATED_BY_ADMIN"))
                .andExpect(jsonPath("$.auditLogs[0].actorEmail").value("admin@medibee.local"))
                .andReturn();

        // Can immediately log in
        mvc.perform(post("/api/v1/identity/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin.created.doc@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.fullName").value("Dr. Admin Created"));

        // Appears in global audit log
        MvcResult logsResult = mvc.perform(get("/api/v1/identity/admin/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode logs = objectMapper.readTree(logsResult.getResponse().getContentAsString());
        assertThat(logs.toString()).contains("admin.created.doc@medibee.org");
    }

    private record LoginPayload(String email, String password) {
    }
}
