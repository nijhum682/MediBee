package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaDepartmentStore implements DepartmentStore {

    private final DepartmentJpaRepository repository;

    public JpaDepartmentStore(DepartmentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Department save(Department department) {
        return repository.save(department);
    }

    @Override
    public Optional<Department> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Department> findByNameIgnoreCase(String name) {
        return repository.findByNameIgnoreCase(name);
    }

    @Override
    public boolean existsByNameIgnoreCase(String name) {
        return repository.existsByNameIgnoreCase(name);
    }

    @Override
    public boolean existsByCodeIgnoreCase(String code) {
        return repository.existsByCodeIgnoreCase(code);
    }

    @Override
    public List<Department> findAllOrderByNameAsc() {
        return repository.findAllByOrderByNameAsc();
    }

    @Override
    public List<Department> findAllActiveOrderByNameAsc() {
        return repository.findAllByActiveTrueOrderByNameAsc();
    }
}
