package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

@Profile("postgres")
public interface StaffAuditLogJpaRepository extends JpaRepository<StaffAuditLog, UUID> {
    List<StaffAuditLog> findByStaffAccountIdOrderByOccurredAtDesc(UUID staffAccountId);

    List<StaffAuditLog> findAllByOrderByOccurredAtDesc();
}
