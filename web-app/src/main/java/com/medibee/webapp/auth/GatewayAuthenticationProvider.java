package com.medibee.webapp.auth;

import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class GatewayAuthenticationProvider implements AuthenticationProvider {

    private final IdentityAuthClient identityAuthClient;

    public GatewayAuthenticationProvider(IdentityAuthClient identityAuthClient) {
        this.identityAuthClient = identityAuthClient;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String email = authentication.getName();
        Object rawCredentials = authentication.getCredentials();
        String password = rawCredentials != null ? rawCredentials.toString() : "";

        if (email == null || email.isBlank() || password.isBlank()) {
            throw new BadCredentialsException("Email and password are required.");
        }

        AuthenticatedUser user = identityAuthClient.login(email.trim(), password);
        var authority = new SimpleGrantedAuthority("ROLE_" + user.role());
        return new UsernamePasswordAuthenticationToken(user, null, List.of(authority));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
