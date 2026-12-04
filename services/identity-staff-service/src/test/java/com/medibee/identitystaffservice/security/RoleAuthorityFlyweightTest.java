package com.medibee.identitystaffservice.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class RoleAuthorityFlyweightTest {

    @Test
    void returnsCachedSingletonAuthorityPerRole() {
        RoleAuthorityFlyweight instanceA = RoleAuthorityFlyweight.getInstance();
        RoleAuthorityFlyweight instanceB = RoleAuthorityFlyweight.getInstance();
        assertSame(instanceA, instanceB);

        SimpleGrantedAuthority adminA = instanceA.forRole("ADMIN");
        SimpleGrantedAuthority adminB = instanceB.forRole("role_admin");
        assertSame(adminA, adminB);
        assertEquals("ROLE_ADMIN", adminA.getAuthority());
    }
}
