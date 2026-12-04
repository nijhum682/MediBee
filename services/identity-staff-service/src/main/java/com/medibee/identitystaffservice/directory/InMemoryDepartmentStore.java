package com.medibee.identitystaffservice.directory;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryDepartmentStore implements DepartmentStore {

    private final Map<UUID, Department> departments = new ConcurrentHashMap<>();

    public InMemoryDepartmentStore() {
        seed("Internal Medicine", "IMED", "Comprehensive adult primary care and chronic condition management.");
        seed("Cardiology", "CARD", "Heart health, diagnostics, and interventional cardiac care.");
        seed("Neurology", "NEUR", "Brain, spine, and nervous system specialist consultations.");
        seed("Pediatrics", "PEDS", "Dedicated medical care for infants, children, and adolescents.");
        seed("Diagnostics", "DIAG", "Clinical pathology, imaging, and preventive health screening.");
    }

    private void seed(String name, String code, String description) {
        UUID id = UUID.nameUUIDFromBytes(("dept:" + code).getBytes());
        save(new Department(id, name, code, description, true, Instant.now()));
    }

    @Override
    public Department save(Department department) {
        departments.put(department.getId(), department);
        return department;
    }

    @Override
    public Optional<Department> findById(UUID id) {
        return Optional.ofNullable(departments.get(id));
    }

    @Override
    public Optional<Department> findByNameIgnoreCase(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return departments.values().stream()
                .filter(d -> d.getName().equalsIgnoreCase(name.trim()))
                .findFirst();
    }

    @Override
    public boolean existsByNameIgnoreCase(String name) {
        return findByNameIgnoreCase(name).isPresent();
    }

    @Override
    public boolean existsByCodeIgnoreCase(String code) {
        if (code == null) {
            return false;
        }
        return departments.values().stream()
                .anyMatch(d -> d.getCode().equalsIgnoreCase(code.trim()));
    }

    @Override
    public List<Department> findAllOrderByNameAsc() {
        return departments.values().stream()
                .sorted(Comparator.comparing(Department::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Department> findAllActiveOrderByNameAsc() {
        return departments.values().stream()
                .filter(Department::isActive)
                .sorted(Comparator.comparing(Department::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
