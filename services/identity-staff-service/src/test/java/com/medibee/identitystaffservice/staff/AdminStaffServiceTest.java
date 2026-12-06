package com.medibee.identitystaffservice.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.identitystaffservice.auth.AuthAccount;
import com.medibee.identitystaffservice.auth.AuthAccountStore;
import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import com.medibee.identitystaffservice.security.JwtClaims;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminStaffServiceTest {

    @Mock
    private StaffAccountStore staffAccountStore;
    @Mock
    private AuthAccountStore authAccountStore;
    @Mock
    private StaffDocumentStore documentStore;
    @Mock
    private StaffAuditLogStore auditLogStore;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminStaffService service;
    private JwtClaims adminClaims;

    @BeforeEach
    void setUp() {
        service = new AdminStaffService(staffAccountStore, authAccountStore, documentStore, auditLogStore, passwordEncoder);
        adminClaims = new JwtClaims(UUID.randomUUID(), "admin@medibee.local", "Farhana Kabir", AuthRole.ADMIN, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));
    }

    @Test
    void listStaffFiltersByStatusAndRoleAndComputesCounts() {
        StaffAccount doc = staff(StaffRole.DOCTOR, AccountStatus.PENDING);
        StaffAccount asst = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        when(staffAccountStore.findAllOrderByCreatedAtDesc()).thenReturn(List.of(doc, asst));
        when(documentStore.findByStaffAccountId(doc.getId())).thenReturn(List.of());

        AdminStaffListResponse resp = service.listStaff(AccountStatus.PENDING, StaffRole.DOCTOR);

        assertEquals(1, resp.accounts().size());
        assertEquals(2, resp.counts().total());
        assertEquals(1, resp.counts().pending());
        assertEquals(1, resp.counts().active());
    }

    @Test
    void approveStaffTransitionsPendingToActiveAndAudits() {
        StaffAccount pending = staff(StaffRole.DOCTOR, AccountStatus.PENDING);
        AuthAccount auth = new AuthAccount(pending.getId(), pending.getFullName(), pending.getEmail(), pending.getPhone(), "hash", AuthRole.DOCTOR, AuthStatus.PENDING, Instant.now());
        when(staffAccountStore.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(authAccountStore.findById(pending.getId())).thenReturn(Optional.of(auth));
        when(documentStore.findByStaffAccountId(pending.getId())).thenReturn(List.of());
        when(auditLogStore.findByStaffAccountIdOrderByOccurredAtDesc(pending.getId())).thenReturn(List.of());

        AdminStaffDetailResponse resp = service.approveStaff(pending.getId(), "Verified BMDC", adminClaims);

        assertEquals(AccountStatus.ACTIVE, resp.account().status());
        assertEquals(AuthStatus.ACTIVE, auth.getStatus());
        verify(auditLogStore).save(any());
    }

    @Test
    void approveStaffThrowsWhenAlreadyActive() {
        StaffAccount active = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        when(staffAccountStore.findById(active.getId())).thenReturn(Optional.of(active));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.approveStaff(active.getId(), null, adminClaims));
    }

    @Test
    void rejectStaffRequiresPendingAndReason() {
        StaffAccount pending = staff(StaffRole.ASSISTANT, AccountStatus.PENDING);
        when(staffAccountStore.findById(pending.getId())).thenReturn(Optional.of(pending));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.rejectStaff(pending.getId(), "  ", adminClaims));

        StaffAccount active = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        when(staffAccountStore.findById(active.getId())).thenReturn(Optional.of(active));
        assertThrows(InvalidStatusTransitionException.class,
                () -> service.rejectStaff(active.getId(), "Invalid doc", adminClaims));
    }

    @Test
    void rejectStaffTransitionsPendingToRejected() {
        StaffAccount pending = staff(StaffRole.ASSISTANT, AccountStatus.PENDING);
        when(staffAccountStore.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(authAccountStore.findById(pending.getId())).thenReturn(Optional.empty());
        when(authAccountStore.findByEmailIgnoreCase(pending.getEmail())).thenReturn(Optional.empty());
        when(documentStore.findByStaffAccountId(pending.getId())).thenReturn(List.of());
        when(auditLogStore.findByStaffAccountIdOrderByOccurredAtDesc(pending.getId())).thenReturn(List.of());

        AdminStaffDetailResponse resp = service.rejectStaff(pending.getId(), "Missing certificate", adminClaims);

        assertEquals(AccountStatus.REJECTED, resp.account().status());
        verify(auditLogStore).save(any());
    }

    @Test
    void updateStatusSuspendsActiveStaffWithReason() {
        StaffAccount active = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        when(staffAccountStore.findById(active.getId())).thenReturn(Optional.of(active));
        when(authAccountStore.findById(active.getId())).thenReturn(Optional.empty());
        when(authAccountStore.findByEmailIgnoreCase(active.getEmail())).thenReturn(Optional.empty());
        when(documentStore.findByStaffAccountId(active.getId())).thenReturn(List.of());
        when(auditLogStore.findByStaffAccountIdOrderByOccurredAtDesc(active.getId())).thenReturn(List.of());

        AdminStaffDetailResponse resp = service.updateStatus(active.getId(), AccountStatus.SUSPENDED, "Policy violation", adminClaims);

        assertEquals(AccountStatus.SUSPENDED, resp.account().status());
    }

    @Test
    void updateStatusThrowsWhenSuspendingWithoutReasonOrSettingPending() {
        StaffAccount active = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        when(staffAccountStore.findById(active.getId())).thenReturn(Optional.of(active));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.updateStatus(active.getId(), AccountStatus.SUSPENDED, "", adminClaims));
        assertThrows(InvalidStatusTransitionException.class,
                () -> service.updateStatus(active.getId(), AccountStatus.PENDING, "reason", adminClaims));
    }

    @Test
    void getStaffDetailThrowsWhenNotFound() {
        UUID missing = UUID.randomUUID();
        when(staffAccountStore.findById(missing)).thenReturn(Optional.empty());

        assertThrows(StaffNotFoundException.class, () -> service.getStaffDetail(missing));
    }

    private StaffAccount staff(StaffRole role, AccountStatus status) {
        UUID id = UUID.randomUUID();
        return new StaffAccount(id, "Staff " + role, id + "@medibee.local", "+88017", "hash", role, status, null, "Medicine", "Medicine", Instant.now());
    }
}
