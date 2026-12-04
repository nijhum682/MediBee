package com.medibee.identitystaffservice.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class PatientRegistrationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void registersPatientAndNeverReturnsPassword() throws Exception {
        String body = """
                {
                  "fullName": "Nadia Rahman",
                  "email": "Nadia.Rahman@Example.com",
                  "phone": "+880 1711-000111",
                  "password": "StrongPass123"
                }
                """;

        MvcResult result = mvc.perform(post("/api/v1/identity/patients/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.fullName").value("Nadia Rahman"))
                .andExpect(jsonPath("$.email").value("nadia.rahman@example.com"))
                .andExpect(jsonPath("$.phone").value("+880 1711-000111"))
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("StrongPass123");
    }

    @Test
    void rejectsDuplicateEmailRegardlessOfCase() throws Exception {
        String first = """
                {
                  "fullName": "Tariq Hasan",
                  "email": "tariq.hasan@example.com",
                  "phone": "01711000222",
                  "password": "StrongPass123"
                }
                """;
        String duplicate = """
                {
                  "fullName": "Tariq Hasan Clone",
                  "email": "TARIQ.HASAN@EXAMPLE.COM",
                  "phone": "01711000333",
                  "password": "AnotherPass123"
                }
                """;

        mvc.perform(post("/api/v1/identity/patients/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/identity/patients/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").isNotEmpty());
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        String invalid = """
                {
                  "fullName": " ",
                  "email": "not-an-email",
                  "phone": "abc",
                  "password": "short"
                }
                """;

        mvc.perform(post("/api/v1/identity/patients/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").isNotEmpty())
                .andExpect(jsonPath("$.errors.email").isNotEmpty())
                .andExpect(jsonPath("$.errors.phone").isNotEmpty())
                .andExpect(jsonPath("$.errors.password").isNotEmpty());
    }

    @Test
    void hashesPasswordWithBCrypt() {
        InMemoryPatientAccountStore store = new InMemoryPatientAccountStore();
        final PatientAccount[] savedHolder = new PatientAccount[1];
        PatientAccountStore capturingStore = new PatientAccountStore() {
            @Override
            public boolean existsByEmailIgnoreCase(String email) {
                return store.existsByEmailIgnoreCase(email);
            }

            @Override
            public PatientAccount save(PatientAccount account) {
                savedHolder[0] = account;
                return store.save(account);
            }
        };

        PatientRegistrationService service = new PatientRegistrationService(capturingStore, passwordEncoder);
        PatientAccountResponse response = service.register(new PatientRegistrationRequest(
                "Amina Begum",
                "amina@example.com",
                "01711000444",
                "MySecret123"));

        assertThat(response.email()).isEqualTo("amina@example.com");
        assertThat(savedHolder[0]).isNotNull();
        assertThat(savedHolder[0].getPasswordHash()).isNotEqualTo("MySecret123");
        assertThat(passwordEncoder.matches("MySecret123", savedHolder[0].getPasswordHash())).isTrue();
    }
}
