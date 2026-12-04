package com.medibee.identitystaffservice.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthAccountJpaRepository extends JpaRepository<AuthAccount, UUID> {

    Optional<AuthAccount> findByEmailIgnoreCase(String email);
}
