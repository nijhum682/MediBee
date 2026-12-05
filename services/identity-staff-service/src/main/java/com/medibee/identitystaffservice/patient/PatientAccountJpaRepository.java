package com.medibee.identitystaffservice.patient;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientAccountJpaRepository extends JpaRepository<PatientAccount, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<PatientAccount> findByEmailIgnoreCase(String email);
}
