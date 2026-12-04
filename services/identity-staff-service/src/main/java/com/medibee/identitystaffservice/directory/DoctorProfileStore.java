package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorProfileStore {
    DoctorProfile save(DoctorProfile profile);

    Optional<DoctorProfile> findByDoctorId(UUID doctorId);

    List<DoctorProfile> findAll();
}
