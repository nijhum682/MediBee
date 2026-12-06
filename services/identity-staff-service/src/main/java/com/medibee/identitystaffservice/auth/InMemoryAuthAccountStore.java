package com.medibee.identitystaffservice.auth;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("local")
public class InMemoryAuthAccountStore implements AuthAccountStore {

    private final Map<UUID, AuthAccount> byId = new ConcurrentHashMap<>();
    private final Map<String, AuthAccount> byEmail = new ConcurrentHashMap<>();

    public InMemoryAuthAccountStore(PasswordEncoder passwordEncoder) {
        String demoHash = passwordEncoder.encode("MediBee123!");
        seed("Rahim Uddin", "patient@medibee.local", "+8801711000001", demoHash, AuthRole.PATIENT, AuthStatus.ACTIVE);
        seed("Dr. Nusrat Jahan", "doctor@medibee.local", "+8801711000002", demoHash, AuthRole.DOCTOR, AuthStatus.ACTIVE);
        seed("Tariq Hasan", "assistant@medibee.local", "+8801711000003", demoHash, AuthRole.ASSISTANT, AuthStatus.ACTIVE);
        seed("Farhana Kabir", "admin@medibee.local", "+8801711000004", demoHash, AuthRole.ADMIN, AuthStatus.ACTIVE);
        seed("Dr. Pending Review", "pending@medibee.local", "+8801711000005", demoHash, AuthRole.DOCTOR, AuthStatus.PENDING);
        seed("Suspended Assistant", "suspended@medibee.local", "+8801711000006", demoHash, AuthRole.ASSISTANT, AuthStatus.SUSPENDED);
        seed("Nadia Akter", "pending.assistant@medibee.local", "+8801711000007", demoHash, AuthRole.ASSISTANT, AuthStatus.PENDING);
    }

    private void seed(
            String fullName,
            String email,
            String phone,
            String passwordHash,
            AuthRole role,
            AuthStatus status) {
        save(new AuthAccount(
                UUID.nameUUIDFromBytes(email.getBytes()),
                fullName,
                email,
                phone,
                passwordHash,
                role,
                status,
                Instant.now()));
    }

    @Override
    public Optional<AuthAccount> findByEmailIgnoreCase(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byEmail.get(email.trim().toLowerCase(Locale.ROOT)));
    }

    @Override
    public Optional<AuthAccount> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public AuthAccount save(AuthAccount account) {
        byId.put(account.getId(), account);
        byEmail.put(account.getEmail().trim().toLowerCase(Locale.ROOT), account);
        return account;
    }
}
