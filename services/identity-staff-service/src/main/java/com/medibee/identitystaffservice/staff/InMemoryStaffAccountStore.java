package com.medibee.identitystaffservice.staff;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryStaffAccountStore implements StaffAccountStore {

    private final Map<UUID, StaffAccount> accounts = new ConcurrentHashMap<>();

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
