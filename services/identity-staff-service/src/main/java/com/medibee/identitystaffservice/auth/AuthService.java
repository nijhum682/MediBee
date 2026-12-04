package com.medibee.identitystaffservice.auth;

import com.medibee.identitystaffservice.security.JwtService;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthAccountStore accountStore;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            AuthAccountStore accountStore,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.accountStore = accountStore;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        AuthAccount account = accountStore.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        switch (account.getStatus()) {
            case PENDING -> throw new AccountBlockedException(
                    "ACCOUNT_PENDING",
                    "Your account is pending administrator approval.");
            case SUSPENDED -> throw new AccountBlockedException(
                    "ACCOUNT_SUSPENDED",
                    "Your account has been suspended. Please contact an administrator.");
            case REJECTED -> throw new AccountBlockedException(
                    "ACCOUNT_REJECTED",
                    "Your registration request was rejected.");
            case ACTIVE -> {
                String token = jwtService.issueToken(
                        account.getId(),
                        account.getEmail(),
                        account.getFullName(),
                        account.getRole(),
                        account.getStatus());
                return new LoginResponse(
                        token,
                        "Bearer",
                        jwtService.getExpirationSeconds(),
                        new AccountSummary(
                                account.getId(),
                                account.getFullName(),
                                account.getEmail(),
                                account.getRole(),
                                account.getStatus()));
            }
        }
        throw new IllegalStateException("Unhandled account status: " + account.getStatus());
    }
}
