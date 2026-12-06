package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryStaffAccountStore implements StaffAccountStore {

    private final Map<UUID, StaffAccount> accounts = new ConcurrentHashMap<>();

    public InMemoryStaffAccountStore(PasswordEncoder passwordEncoder) {
        String demoHash = passwordEncoder.encode("MediBee123!");
        seed("Dr. Nusrat Jahan", "doctor@medibee.local", "+8801711000002", demoHash,
                StaffRole.DOCTOR, AccountStatus.ACTIVE, "BMDC-D-1024", "Internal Medicine", null);
        seed("Tariq Hasan", "assistant@medibee.local", "+8801711000003", demoHash,
                StaffRole.ASSISTANT, AccountStatus.ACTIVE, null, null, "Outpatient Triage");
        seed("Dr. Pending Review", "pending@medibee.local", "+8801711000005", demoHash,
                StaffRole.DOCTOR, AccountStatus.PENDING, "BMDC-P-4410", "Cardiology", null);
        seed("Suspended Assistant", "suspended@medibee.local", "+8801711000006", demoHash,
                StaffRole.ASSISTANT, AccountStatus.SUSPENDED, null, null, "Emergency Desk");
        seed("Nadia Akter", "pending.assistant@medibee.local", "+8801711000007", demoHash,
                StaffRole.ASSISTANT, AccountStatus.PENDING, null, null, "Outpatient Desk");
    }

    private void seed(
            String fullName,
            String email,
            String phone,
            String passwordHash,
            StaffRole role,
            AccountStatus status,
            String bmdcNumber,
            String specialization,
            String department) {
        save(new StaffAccount(
                UUID.nameUUIDFromBytes(email.getBytes()),
                fullName,
                email,
                phone,
                passwordHash,
                role,
                status,
                bmdcNumber,
                specialization,
                department,
                Instant.now()));
    }

    @Override
    public StaffAccount save(StaffAccount account) {
        accounts.put(account.getId(), account);
        return account;
    }

    @Override
    public Optional<StaffAccount> findById(UUID id) {
        return Optional.ofNullable(accounts.get(id));
    }

    @Override
    public List<StaffAccount> findAllOrderByCreatedAtDesc() {
        return accounts.values().stream()
                .sorted(Comparator.comparing(StaffAccount::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public Optional<StaffAccount> findByEmailIgnoreCase(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return accounts.values().stream()
                .filter(account -> account.getEmail().equalsIgnoreCase(email))
                .findFirst();
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return findByEmailIgnoreCase(email).isPresent();
    }

    @Override
    public boolean existsByBmdcNumberIgnoreCase(String bmdcNumber) {
        if (bmdcNumber == null) {
            return false;
        }
        return accounts.values().stream()
                .anyMatch(account -> account.getBmdcNumber() != null
                        && account.getBmdcNumber().equalsIgnoreCase(bmdcNumber));
    }
}
