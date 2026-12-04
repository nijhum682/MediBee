package com.medibee.identitystaffservice.staff;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryStaffAuditLogStore implements StaffAuditLogStore {

    private final List<StaffAuditLog> logs = new CopyOnWriteArrayList<>();

    @Override
    public StaffAuditLog save(StaffAuditLog log) {
        logs.add(0, log);
        return log;
    }

    @Override
    public List<StaffAuditLog> findByStaffAccountIdOrderByOccurredAtDesc(UUID staffAccountId) {
        return logs.stream()
                .filter(log -> log.getStaffAccountId().equals(staffAccountId))
                .sorted(Comparator.comparing(StaffAuditLog::getOccurredAt).reversed())
                .toList();
    }

    @Override
    public List<StaffAuditLog> findAllOrderByOccurredAtDesc() {
        return logs.stream()
                .sorted(Comparator.comparing(StaffAuditLog::getOccurredAt).reversed())
                .toList();
    }
}
