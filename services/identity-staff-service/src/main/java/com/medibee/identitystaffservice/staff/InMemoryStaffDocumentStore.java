package com.medibee.identitystaffservice.staff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryStaffDocumentStore implements StaffDocumentStore {

    private final Map<UUID, List<StaffDocument>> byStaffId = new ConcurrentHashMap<>();

    @Override
    public List<StaffDocument> saveAll(List<StaffDocument> documents) {
        for (StaffDocument doc : documents) {
            byStaffId.computeIfAbsent(doc.getStaffAccountId(), ignored -> Collections.synchronizedList(new ArrayList<>()))
                    .add(doc);
        }
        return documents;
    }

    @Override
    public List<StaffDocument> findByStaffAccountId(UUID staffAccountId) {
        return List.copyOf(byStaffId.getOrDefault(staffAccountId, List.of()));
    }
}
