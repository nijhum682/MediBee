package com.medibee.identitystaffservice.directory;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryDoctorProfileStore implements DoctorProfileStore {

    private final Map<UUID, DoctorProfile> profiles = new ConcurrentHashMap<>();

    public InMemoryDoctorProfileStore() {
        UUID activeDoctorId = UUID.nameUUIDFromBytes("doctor@medibee.local".getBytes());
        UUID imedDeptId = UUID.nameUUIDFromBytes("dept:IMED".getBytes());
        save(new DoctorProfile(
                activeDoctorId,
                imedDeptId,
                "Senior Consultant",
                "MBBS, FCPS (Medicine)",
                "Experienced internal medicine specialist focused on preventive care, diabetes, and hypertension management.",
                11,
                "Room 204, Level 2",
                800,
                true,
                Instant.now()));
    }

    @Override
    public DoctorProfile save(DoctorProfile profile) {
        profiles.put(profile.getDoctorId(), profile);
        return profile;
    }

    @Override
    public Optional<DoctorProfile> findByDoctorId(UUID doctorId) {
        return Optional.ofNullable(profiles.get(doctorId));
    }

    @Override
    public List<DoctorProfile> findAll() {
        return List.copyOf(profiles.values());
    }
}
