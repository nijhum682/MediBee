package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.UUID;

public interface StaffDocumentStore {
    List<StaffDocument> saveAll(List<StaffDocument> documents);

    List<StaffDocument> findByStaffAccountId(UUID staffAccountId);
}
