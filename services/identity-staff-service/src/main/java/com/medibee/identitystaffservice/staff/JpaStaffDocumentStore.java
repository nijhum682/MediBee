package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaStaffDocumentStore implements StaffDocumentStore {

    private final StaffDocumentJpaRepository repository;

    public JpaStaffDocumentStore(StaffDocumentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<StaffDocument> saveAll(List<StaffDocument> documents) {
        return repository.saveAll(documents);
    }

    @Override
    public List<StaffDocument> findByStaffAccountId(UUID staffAccountId) {
        return repository.findByStaffAccountId(staffAccountId);
    }
}
