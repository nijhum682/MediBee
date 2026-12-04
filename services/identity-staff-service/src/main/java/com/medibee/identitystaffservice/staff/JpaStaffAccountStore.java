package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaStaffAccountStore implements StaffAccountStore {

    private final StaffAccountJpaRepository repository;

    public JpaStaffAccountStore(StaffAccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public StaffAccount save(StaffAccount account) {
        return repository.save(account);
    }

    @Override
    public Optional<StaffAccount> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public List<StaffAccount> findAllOrderByCreatedAtDesc() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    public Optional<StaffAccount> findByEmailIgnoreCase(String email) {
        return repository.findByEmailIgnoreCase(email);
    }

    @Override
    public boolean existsByEmailIgnoreCase(String email) {
        return repository.existsByEmailIgnoreCase(email);
    }

    @Override
    public boolean existsByBmdcNumberIgnoreCase(String bmdcNumber) {
        return repository.existsByBmdcNumberIgnoreCase(bmdcNumber);
    }
}
