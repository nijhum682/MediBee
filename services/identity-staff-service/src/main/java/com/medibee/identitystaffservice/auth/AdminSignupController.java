package com.medibee.identitystaffservice.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminSignupController {
    private final AuthAccountStore accounts;
    private final PasswordEncoder encoder;
    private final String signupCode;

    public AdminSignupController(AuthAccountStore accounts, PasswordEncoder encoder,
            @Value("${MEDIBEE_ADMIN_SIGNUP_CODE:}") String signupCode) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.signupCode = signupCode;
    }

    public record Signup(@NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 255) String email, @NotBlank @Size(max = 20) String phone,
            @NotBlank @Size(min = 8, max = 72) String password, @NotBlank String code) {}

    @PostMapping("/api/v1/identity/auth/register-admin")
    public synchronized ResponseEntity<Void> register(@Valid @RequestBody Signup form) {
        if (signupCode.isBlank() || !MessageDigest.isEqual(signupCode.getBytes(StandardCharsets.UTF_8),
                form.code().getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String email = form.email().trim().toLowerCase(Locale.ROOT);
        if (accounts.findByEmailIgnoreCase(email).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        accounts.save(new AuthAccount(UUID.randomUUID(), form.fullName().trim(), email, form.phone().trim(),
                encoder.encode(form.password()), AuthRole.ADMIN, AuthStatus.ACTIVE, Instant.now()));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
