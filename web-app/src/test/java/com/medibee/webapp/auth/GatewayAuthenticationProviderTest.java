package com.medibee.webapp.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

@ExtendWith(MockitoExtension.class)
class GatewayAuthenticationProviderTest {

    @Mock
    private IdentityAuthClient identityAuthClient;

    private GatewayAuthenticationProvider provider;

    @BeforeEach
    void setUp() {
        provider = new GatewayAuthenticationProvider(identityAuthClient);
    }

    @Test
    void authenticateTrimsEmailAndReturnsAuthenticatedTokenWithRoleAuthority() {
        AuthenticatedUser user = new AuthenticatedUser(
                UUID.randomUUID(), "Dr. Nusrat", "doctor@medibee.local", "DOCTOR", "ACTIVE", "jwt");
        when(identityAuthClient.login("doctor@medibee.local", "MediBee123!")).thenReturn(user);

        Authentication auth = provider.authenticate(
                new UsernamePasswordAuthenticationToken("  doctor@medibee.local ", "MediBee123!"));

        assertEquals(user, auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_DOCTOR")));
        verify(identityAuthClient).login("doctor@medibee.local", "MediBee123!");
    }

    @Test
    void authenticateRejectsBlankEmail() {
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(new UsernamePasswordAuthenticationToken("  ", "MediBee123!")));
    }

    @Test
    void authenticateRejectsBlankOrNullPassword() {
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(new UsernamePasswordAuthenticationToken("doctor@medibee.local", "")));
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(new UsernamePasswordAuthenticationToken("doctor@medibee.local", null)));
    }

    @Test
    void supportsUsernamePasswordAuthenticationTokenOnly() {
        assertTrue(provider.supports(UsernamePasswordAuthenticationToken.class));
        assertFalse(provider.supports(TestingAuthenticationToken.class));
    }
}
