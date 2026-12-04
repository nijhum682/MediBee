package com.medibee.identitystaffservice.patient;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaPatientAccountStore implements PatientAccountStore {

    private final PatientAccountJpaRepository repository;

    public JpaPatientAccountStore(PatientAccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return repository.existsByEmailIgnoreCase(email);
    }

    @Override
    public PatientAccount save(PatientAccount account) {
        return repository.save(account);
    }
}
