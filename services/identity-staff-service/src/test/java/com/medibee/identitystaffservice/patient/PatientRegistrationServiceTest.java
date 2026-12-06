package com.medibee.identitystaffservice.patient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PatientRegistrationServiceTest {

    @Mock
    private PatientAccountStore store;
    @Mock
    private PasswordEncoder passwordEncoder;

    private PatientRegistrationService service;

    @BeforeEach
    void setUp() {
        service = new PatientRegistrationService(store, passwordEncoder);
    }

    @Test
    void registerNormalizesFieldsAndEncodesPassword() {
        when(store.existsByEmailIgnoreCase("ayesha@medibee.local")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("encoded-hash");
        when(store.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PatientAccountResponse resp = service.register(new PatientRegistrationRequest(
                "  Ayesha Siddiqua ", "  AYESHA@medibee.local ", " +8801711000011 ", "Secret123!"));

        assertEquals("Ayesha Siddiqua", resp.fullName());
        assertEquals("ayesha@medibee.local", resp.email());
        assertEquals("PATIENT", resp.role());
        assertEquals("ACTIVE", resp.status());

        ArgumentCaptor<PatientAccount> captor = ArgumentCaptor.forClass(PatientAccount.class);
        verify(store).save(captor.capture());
        assertEquals("encoded-hash", captor.getValue().getPasswordHash());
        assertEquals("+8801711000011", captor.getValue().getPhone());
    }

    @Test
    void registerThrowsDuplicateEmailWhenAlreadyExists() {
        when(store.existsByEmailIgnoreCase("dup@medibee.local")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> service.register(new PatientRegistrationRequest(
                "Dup User", "dup@medibee.local", "+8801711", "Secret123!")));
    }

    @Test
    void registerThrowsDuplicateEmailOnDatabaseConstraintViolation() {
        when(store.existsByEmailIgnoreCase("race@medibee.local")).thenReturn(false);
        when(passwordEncoder.encode("Secret123!")).thenReturn("hash");
        when(store.save(any())).thenThrow(new DataIntegrityViolationException("unique violation"));

        assertThrows(DuplicateEmailException.class, () -> service.register(new PatientRegistrationRequest(
                "Race User", "race@medibee.local", "+8801711", "Secret123!")));
    }

    @Test
    void registerAssignsActiveStatusAndPatientRole() {
        when(store.existsByEmailIgnoreCase("new@medibee.local")).thenReturn(false);
        when(passwordEncoder.encode("Pass123!")).thenReturn("h");
        when(store.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PatientAccountResponse resp = service.register(new PatientRegistrationRequest(
                "New Patient", "new@medibee.local", "+8801700000000", "Pass123!"));

        assertEquals("ACTIVE", resp.status());
        assertEquals("PATIENT", resp.role());
    }
}
