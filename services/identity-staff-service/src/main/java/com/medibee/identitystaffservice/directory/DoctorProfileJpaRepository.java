package com.medibee.identitystaffservice.directory;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorProfileJpaRepository extends JpaRepository<DoctorProfile, UUID> {
}
