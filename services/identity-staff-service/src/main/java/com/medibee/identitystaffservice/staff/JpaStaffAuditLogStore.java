package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaStaffAuditLogStore implements StaffAuditLogStore {

    private final StaffAuditLogJpaRepository repository;

    public JpaStaffAuditLogStore(StaffAuditLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public StaffAuditLog save(StaffAuditLog log) {
        return repository.save(log);
    }

    @Override
    public List<StaffAuditLog> findByStaffAccountIdOrderByOccurredAtDesc(UUID staffAccountId) {
        return repository.findByStaffAccountIdOrderByOccurredAtDesc(staffAccountId);
    }

    @Override
    public List<StaffAuditLog> findAllOrderByOccurredAtDesc() {
        return repository.findAllByOrderByOccurredAtDesc();
    }
}
