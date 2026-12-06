package com.medibee.identitystaffservice.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.identitystaffservice.auth.AuthAccountStore;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class StaffRegistrationServiceTest {

    @Mock
    private StaffAccountStore accountStore;
    @Mock
    private AuthAccountStore authAccountStore;
    @Mock
    private StaffDocumentStore documentStore;
    @Mock
    private DocumentStorage documentStorageService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private StaffRegistrationService service;

    @BeforeEach
    void setUp() {
        service = new StaffRegistrationService(accountStore, authAccountStore, documentStore, documentStorageService, passwordEncoder);
    }

    @Test
    void registerDoctorSavesPendingDoctorAuthAndDocuments() {
        when(accountStore.existsByEmailIgnoreCase("doc@medibee.local")).thenReturn(false);
        when(authAccountStore.findByEmailIgnoreCase("doc@medibee.local")).thenReturn(Optional.empty());
        when(accountStore.existsByBmdcNumberIgnoreCase("BMDC-999")).thenReturn(false);
        when(documentStorageService.storeAll(any(), any())).thenReturn(List.of());
        when(passwordEncoder.encode("Pass123!")).thenReturn("encoded");

        StaffAccountResponse resp = service.registerDoctor(
                new DoctorRegistrationRequest(" Dr. Karim ", " DOC@medibee.local ", "+8801711", "Pass123!", "bmdc-999", "Cardiology"),
                List.of());

        assertEquals(StaffRole.DOCTOR, resp.role());
        assertEquals(AccountStatus.PENDING, resp.status());
        assertEquals("BMDC-999", resp.bmdcNumber());
        verify(accountStore).save(any());
        verify(authAccountStore).save(any());
        verify(documentStore).saveAll(any());
    }

    @Test
    void registerDoctorRejectsDuplicateEmail() {
        when(accountStore.existsByEmailIgnoreCase("doc@medibee.local")).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.registerDoctor(
                new DoctorRegistrationRequest("Dr. Karim", "doc@medibee.local", "+8801711", "Pass123!", "BMDC-999", "Cardiology"),
                List.of()));
    }

    @Test
    void registerDoctorRejectsDuplicateBmdc() {
        when(accountStore.existsByEmailIgnoreCase("doc@medibee.local")).thenReturn(false);
        when(authAccountStore.findByEmailIgnoreCase("doc@medibee.local")).thenReturn(Optional.empty());
        when(accountStore.existsByBmdcNumberIgnoreCase("BMDC-999")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> service.registerDoctor(
                new DoctorRegistrationRequest("Dr. Karim", "doc@medibee.local", "+8801711", "Pass123!", "bmdc-999", "Cardiology"),
                List.of()));
    }

    @Test
    void registerAssistantSavesPendingAssistantWithDepartment() {
        when(accountStore.existsByEmailIgnoreCase("asst@medibee.local")).thenReturn(false);
        when(authAccountStore.findByEmailIgnoreCase("asst@medibee.local")).thenReturn(Optional.empty());
        when(documentStorageService.storeAll(any(), any())).thenReturn(List.of());
        when(passwordEncoder.encode("Pass123!")).thenReturn("encoded");

        StaffAccountResponse resp = service.registerAssistant(
                new AssistantRegistrationRequest("Masum Hoque", "ASST@medibee.local", "+8801711", "Pass123!", "Medicine"),
                List.of());

        assertEquals(StaffRole.ASSISTANT, resp.role());
        assertEquals(AccountStatus.PENDING, resp.status());
        assertEquals("Medicine", resp.department());
        verify(accountStore).save(any());
        verify(authAccountStore).save(any());
    }

    @Test
    void registerAssistantRejectsDuplicateAuthEmail() {
        when(accountStore.existsByEmailIgnoreCase("asst@medibee.local")).thenReturn(false);
        when(authAccountStore.findByEmailIgnoreCase("asst@medibee.local"))
                .thenReturn(Optional.of(org.mockito.Mockito.mock(com.medibee.identitystaffservice.auth.AuthAccount.class)));

        assertThrows(DuplicateResourceException.class, () -> service.registerAssistant(
                new AssistantRegistrationRequest("Masum", "asst@medibee.local", "+8801711", "Pass123!", "Medicine"),
                List.of()));
    }
}
