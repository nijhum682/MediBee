package com.medibee.patientmedicalservice.patient;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/**
 * In-memory PatientProfileRepository for the database-free local profile.
 */
@Repository
@Profile("local")
public class InMemoryPatientProfileRepository implements PatientProfileRepository {

    private final Map<UUID, PatientProfile> store = new ConcurrentHashMap<>();

    @Override
    public Optional<PatientProfile> findByIdentityUserId(UUID identityUserId) {
        return Optional.ofNullable(store.get(identityUserId));
    }

    @Override
    public PatientProfile save(PatientProfile profile) {
        store.put(profile.getIdentityUserId(), profile);
        return profile;
    }
}
