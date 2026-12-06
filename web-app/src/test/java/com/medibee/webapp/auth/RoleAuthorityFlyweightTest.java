package com.medibee.webapp.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

class RoleAuthorityFlyweightTest {

    @Test
    void forRolePrefixesRoleAndReusesFlyweightInstance() {
        RoleAuthorityFlyweight flyweight = RoleAuthorityFlyweight.getInstance();
        GrantedAuthority first = flyweight.forRole("doctor");
        GrantedAuthority second = flyweight.forRole(" DOCTOR ");

        assertEquals("ROLE_DOCTOR", first.getAuthority());
        assertSame(first, second);
    }

    @Test
    void forRoleHandlesAllCoreRoles() {
        RoleAuthorityFlyweight flyweight = RoleAuthorityFlyweight.getInstance();
        assertEquals("ROLE_ADMIN", flyweight.forRole("ADMIN").getAuthority());
        assertEquals("ROLE_ASSISTANT", flyweight.forRole("ASSISTANT").getAuthority());
        assertEquals("ROLE_PATIENT", flyweight.forRole("PATIENT").getAuthority());
    }
}
