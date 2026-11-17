package com.medibee.identitystaffservice.patient;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!postgres")
public class InMemoryPatientAccountStore implements PatientAccountStore {

    private final ConcurrentHashMap<String, PatientAccount> accountsByEmail = new ConcurrentHashMap<>();

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        if (email == null) {
            return false;
        }
        return accountsByEmail.containsKey(normalize(email));
    }

    @Override
    public PatientAccount save(PatientAccount account) {
        String key = normalize(account.getEmail());
        PatientAccount existing = accountsByEmail.putIfAbsent(key, account);
        if (existing != null) {
            throw new DuplicateEmailException();
        }
        return account;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
