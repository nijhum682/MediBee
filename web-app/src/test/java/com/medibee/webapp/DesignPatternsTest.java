package com.medibee.webapp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.medibee.webapp.auth.ProtectedSummaryGateway;
import com.medibee.webapp.auth.RoleAuthorityFlyweight;
import com.medibee.webapp.auth.TokenGuardedSummaryProxy;
import com.medibee.webapp.common.GatewayRestClientFactory;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class DesignPatternsTest {

    @Test
    void roleAuthorityFlyweightReturnsSameInstanceForSameRole() {
        RoleAuthorityFlyweight first = RoleAuthorityFlyweight.getInstance();
        RoleAuthorityFlyweight second = RoleAuthorityFlyweight.getInstance();
        assertSame(first, second);

        SimpleGrantedAuthority doctorA = first.forRole("doctor");
        SimpleGrantedAuthority doctorB = second.forRole("ROLE_DOCTOR");
        assertSame(doctorA, doctorB);
        assertEquals("ROLE_DOCTOR", doctorA.getAuthority());
    }

    @Test
    void gatewayRestClientFactoryCreatesClients() {
        GatewayRestClientFactory factory = new GatewayRestClientFactory("http://localhost:8080");
        assertNotNull(factory.createClient());
    }

    @Test
    void tokenGuardedSummaryProxyShortCircuitsBlankTokens() {
        AtomicBoolean delegated = new AtomicBoolean(false);
        ProtectedSummaryGateway delegate = (path, token) -> {
            delegated.set(true);
            return Map.of("status", "OK");
        };
        TokenGuardedSummaryProxy proxy = new TokenGuardedSummaryProxy(delegate);

        assertTrue(proxy.fetchProtectedSummary("/api/v1/identity/admin/overview", "   ").isEmpty());
        assertEquals(false, delegated.get());

        Map<String, Object> result = proxy.fetchProtectedSummary("/api/v1/identity/admin/overview", "valid-token");
        assertTrue(delegated.get());
        assertEquals("OK", result.get("status"));
    }
}
