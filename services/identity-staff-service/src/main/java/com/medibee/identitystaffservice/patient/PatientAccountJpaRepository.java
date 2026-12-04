package com.medibee.identitystaffservice.patient;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientAccountJpaRepository extends JpaRepository<PatientAccount, UUID> {

    boolean existsByEmailIgnoreCase(String email);
}
