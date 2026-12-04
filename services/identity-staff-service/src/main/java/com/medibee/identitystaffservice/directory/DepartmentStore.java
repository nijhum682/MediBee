package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentStore {
    Department save(Department department);

    Optional<Department> findById(UUID id);

    Optional<Department> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCase(String code);

    List<Department> findAllOrderByNameAsc();

    List<Department> findAllActiveOrderByNameAsc();
}
