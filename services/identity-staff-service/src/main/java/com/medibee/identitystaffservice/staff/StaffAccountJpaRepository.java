package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

@Profile("postgres")
public interface StaffAccountJpaRepository extends JpaRepository<StaffAccount, UUID> {
    List<StaffAccount> findAllByOrderByCreatedAtDesc();

    Optional<StaffAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByBmdcNumberIgnoreCase(String bmdcNumber);
}
