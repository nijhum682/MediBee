package com.medibee.identitystaffservice.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AdminSignupTests {
    @Test
    void signupRequiresConfiguredCodeAndPreservesExistingAccounts() {
        var encoder = new BCryptPasswordEncoder(4);
        var accounts = new InMemoryAuthAccountStore(encoder);
        var request = new AdminSignupController.Signup("Test Admin", "Admin@example.org",
                "+8801711000111", "test-password", "invitation");
        for (String invalid : new String[] {"", "different"}) {
            assertThat(new AdminSignupController(accounts, encoder, invalid).register(request).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(accounts.findByEmailIgnoreCase(request.email())).isEmpty();
        }
        var controller = new AdminSignupController(accounts, encoder, "invitation");
        assertThat(controller.register(request).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var account = accounts.findByEmailIgnoreCase(request.email()).orElseThrow();
        assertThat(account.getRole()).isEqualTo(AuthRole.ADMIN);
        assertThat(account.getStatus()).isEqualTo(AuthStatus.ACTIVE);
        assertThat(encoder.matches(request.password(), account.getPasswordHash())).isTrue();
        assertThat(controller.register(request).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }
}
