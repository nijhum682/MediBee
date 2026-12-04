package com.medibee.identitystaffservice.patient;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PatientRegistrationService {

    private final PatientAccountStore store;
    private final PasswordEncoder passwordEncoder;

    public PatientRegistrationService(PatientAccountStore store, PasswordEncoder passwordEncoder) {
        this.store = store;
        this.passwordEncoder = passwordEncoder;
    }

    public PatientAccountResponse register(PatientRegistrationRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (store.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException();
        }

        String passwordHash = passwordEncoder.encode(request.password());
        PatientAccount account = new PatientAccount(
                UUID.randomUUID(),
                request.fullName().trim(),
                normalizedEmail,
                request.phone().trim(),
                passwordHash,
                "PATIENT",
                "ACTIVE",
                Instant.now());

        try {
            return PatientAccountResponse.from(store.save(account));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateEmailException();
        }
    }
}
