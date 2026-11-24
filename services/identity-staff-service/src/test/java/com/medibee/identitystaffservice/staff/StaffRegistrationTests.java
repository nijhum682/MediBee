package com.medibee.identitystaffservice.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class StaffRegistrationTests {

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

    @Autowired
    private StaffAccountStore accountStore;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void doctorRegistrationCreatesPendingAccountWithUniqueBmdcAndStoredDocument() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents",
                "bmdc-certificate.pdf",
                "application/pdf",
                "%PDF-1.4 sample certificate".getBytes());

        MvcResult result = mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc)
                        .param("fullName", "Dr. Ayesha Rahman")
                        .param("email", "Ayesha.Doctor@medibee.org")
                        .param("phone", "+8801711000001")
                        .param("password", "StrongPass123")
                        .param("bmdcNumber", "bmdc-a10234")
                        .param("specialization", "Cardiology"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.email").value("ayesha.doctor@medibee.org"))
                .andExpect(jsonPath("$.bmdcNumber").value("BMDC-A10234"))
                .andExpect(jsonPath("$.documents.length()").value(1))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        UUID id = UUID.fromString(json.get("id").asText());
        String storageKey = json.get("documents").get(0).get("storageKey").asText();
        assertThat(Files.exists(tempDocsDir.resolve(storageKey))).isTrue();

        StaffAccount saved = accountStore.findById(id).orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass123");
        assertThat(passwordEncoder.matches("StrongPass123", saved.getPasswordHash())).isTrue();
    }

    @Test
    void doctorRegistrationRejectsMissingBmdc() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents",
                "cert.pdf",
                "application/pdf",
                "pdf-bytes".getBytes());

        mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc)
                        .param("fullName", "Dr. Missing BMDC")
                        .param("email", "missing.bmdc@medibee.org")
                        .param("phone", "+8801711000002")
                        .param("password", "StrongPass123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bmdcNumber").exists());
    }

    @Test
    void doctorRegistrationRejectsDuplicateBmdc() throws Exception {
        MockMultipartFile doc1 = new MockMultipartFile(
                "documents", "cert1.pdf", "application/pdf", "pdf-bytes".getBytes());
        MockMultipartFile doc2 = new MockMultipartFile(
                "documents", "cert2.pdf", "application/pdf", "pdf-bytes".getBytes());

        mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc1)
                        .param("fullName", "Dr. First")
                        .param("email", "first.doc@medibee.org")
                        .param("phone", "+8801711000003")
                        .param("password", "StrongPass123")
                        .param("bmdcNumber", "BMDC-DUP-99"))
                .andExpect(status().isCreated());

        mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc2)
                        .param("fullName", "Dr. Second")
                        .param("email", "second.doc@medibee.org")
                        .param("phone", "+8801711000004")
                        .param("password", "StrongPass123")
                        .param("bmdcNumber", "bmdc-dup-99"))
                .andExpect(status().isConflict());
    }

    @Test
    void assistantRegistrationCreatesPendingAccountWithoutBmdc() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents",
                "national-id.png",
                "image/png",
                "png-bytes".getBytes());

        mvc.perform(multipart("/api/v1/identity/staff/assistants/register")
                        .file(doc)
                        .param("fullName", "Nusrat Jahan")
                        .param("email", "nusrat.assistant@medibee.org")
                        .param("phone", "+8801811000001")
                        .param("password", "StrongPass123")
                        .param("department", "Outpatient"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ASSISTANT"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.bmdcNumber").isEmpty())
                .andExpect(jsonPath("$.department").value("Outpatient"))
                .andExpect(jsonPath("$.documents.length()").value(1));
    }

    @Test
    void registrationRejectsMissingOrUnsupportedDocuments() throws Exception {
        mvc.perform(multipart("/api/v1/identity/staff/assistants/register")
                        .param("fullName", "No Document")
                        .param("email", "nodoc@medibee.org")
                        .param("phone", "+8801811000002")
                        .param("password", "StrongPass123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.documents").exists());

        MockMultipartFile exe = new MockMultipartFile(
                "documents", "script.exe", "application/octet-stream", "bad".getBytes());

        mvc.perform(multipart("/api/v1/identity/staff/assistants/register")
                        .file(exe)
                        .param("fullName", "Bad Document")
                        .param("email", "baddoc@medibee.org")
                        .param("phone", "+8801811000003")
                        .param("password", "StrongPass123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.documents").exists());
    }

    @Test
    void pendingStaffCannotAccessStaffFeaturesBeforeApproval() throws Exception {
        MockMultipartFile doc = new MockMultipartFile(
                "documents", "id.jpg", "image/jpeg", "jpg-bytes".getBytes());

        MvcResult result = mvc.perform(multipart("/api/v1/identity/staff/doctors/register")
                        .file(doc)
                        .param("fullName", "Dr. Pending")
                        .param("email", "pending.doc@medibee.org")
                        .param("phone", "+8801711000005")
                        .param("password", "StrongPass123")
                        .param("bmdcNumber", "BMDC-PEND-01"))
                .andExpect(status().isCreated())
                .andReturn();

        UUID id = UUID.fromString(objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asText());

        mvc.perform(get("/api/v1/identity/staff/accounts/{id}/workspace", id))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/v1/identity/staff/auth/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pending.doc@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isForbidden());

        // Simulate administrator approval
        StaffAccount account = accountStore.findById(id).orElseThrow();
        account.setStatus(AccountStatus.ACTIVE);
        accountStore.save(account);

        mvc.perform(get("/api/v1/identity/staff/accounts/{id}/workspace", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mvc.perform(post("/api/v1/identity/staff/auth/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pending.doc@medibee.org\",\"password\":\"StrongPass123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }
}
