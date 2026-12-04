package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaDoctorProfileStore implements DoctorProfileStore {

    private final DoctorProfileJpaRepository repository;

    public JpaDoctorProfileStore(DoctorProfileJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public DoctorProfile save(DoctorProfile profile) {
        return repository.save(profile);
    }

    @Override
    public Optional<DoctorProfile> findByDoctorId(UUID doctorId) {
        return repository.findById(doctorId);
    }

    @Override
    public List<DoctorProfile> findAll() {
        return repository.findAll();
    }
}
