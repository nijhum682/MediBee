package com.medibee.identitystaffservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.identitystaffservice.security.JwtService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AuthAccountStore accountStore;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(accountStore, passwordEncoder, jwtService);
    }

    @Test
    void loginIssuesJwtForActiveAccountAndNormalizesEmail() {
        UUID id = UUID.randomUUID();
        AuthAccount account = new AuthAccount(id, "Dr. Nusrat", "doctor@medibee.local", "+8801711", "hash", AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now());
        when(accountStore.findByEmailIgnoreCase("doctor@medibee.local")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MediBee123!", "hash")).thenReturn(true);
        when(jwtService.issueToken(id, "doctor@medibee.local", "Dr. Nusrat", AuthRole.DOCTOR, AuthStatus.ACTIVE)).thenReturn("jwt-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        LoginResponse response = service.login(new LoginRequest("  DOCTOR@medibee.local ", "MediBee123!"));

        assertEquals("jwt-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(3600L, response.expiresIn());
        assertEquals(AuthRole.DOCTOR, response.account().role());
        verify(accountStore).findByEmailIgnoreCase("doctor@medibee.local");
    }

    @Test
    void loginThrowsInvalidCredentialsWhenEmailMissing() {
        when(accountStore.findByEmailIgnoreCase("missing@medibee.local")).thenReturn(Optional.empty());
        assertThrows(InvalidCredentialsException.class,
                () -> service.login(new LoginRequest("missing@medibee.local", "pass")));
    }

    @Test
    void loginThrowsInvalidCredentialsWhenPasswordMismatch() {
        AuthAccount account = new AuthAccount(UUID.randomUUID(), "Dr. Nusrat", "doctor@medibee.local", "+8801711", "hash", AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now());
        when(accountStore.findByEmailIgnoreCase("doctor@medibee.local")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> service.login(new LoginRequest("doctor@medibee.local", "wrong")));
    }

    @Test
    void loginThrowsAccountBlockedForPendingAccount() {
        AuthAccount account = new AuthAccount(UUID.randomUUID(), "Pending", "pending@medibee.local", "+8801711", "hash", AuthRole.DOCTOR, AuthStatus.PENDING, Instant.now());
        when(accountStore.findByEmailIgnoreCase("pending@medibee.local")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MediBee123!", "hash")).thenReturn(true);

        AccountBlockedException ex = assertThrows(AccountBlockedException.class,
                () -> service.login(new LoginRequest("pending@medibee.local", "MediBee123!")));
        assertEquals("ACCOUNT_PENDING", ex.getCode());
    }

    @Test
    void loginThrowsAccountBlockedForSuspendedAccount() {
        AuthAccount account = new AuthAccount(UUID.randomUUID(), "Suspended", "susp@medibee.local", "+8801711", "hash", AuthRole.ASSISTANT, AuthStatus.SUSPENDED, Instant.now());
        when(accountStore.findByEmailIgnoreCase("susp@medibee.local")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MediBee123!", "hash")).thenReturn(true);

        AccountBlockedException ex = assertThrows(AccountBlockedException.class,
                () -> service.login(new LoginRequest("susp@medibee.local", "MediBee123!")));
        assertEquals("ACCOUNT_SUSPENDED", ex.getCode());
    }

    @Test
    void loginThrowsAccountBlockedForRejectedAccount() {
        AuthAccount account = new AuthAccount(UUID.randomUUID(), "Rejected", "rej@medibee.local", "+8801711", "hash", AuthRole.ASSISTANT, AuthStatus.REJECTED, Instant.now());
        when(accountStore.findByEmailIgnoreCase("rej@medibee.local")).thenReturn(Optional.of(account));
        when(passwordEncoder.matches("MediBee123!", "hash")).thenReturn(true);

        AccountBlockedException ex = assertThrows(AccountBlockedException.class,
                () -> service.login(new LoginRequest("rej@medibee.local", "MediBee123!")));
        assertEquals("ACCOUNT_REJECTED", ex.getCode());
    }
}
