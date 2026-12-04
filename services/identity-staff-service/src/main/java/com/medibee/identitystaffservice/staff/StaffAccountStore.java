package com.medibee.identitystaffservice.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffAccountStore {
    StaffAccount save(StaffAccount account);

    Optional<StaffAccount> findById(UUID id);

    List<StaffAccount> findAllOrderByCreatedAtDesc();

    Optional<StaffAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByBmdcNumberIgnoreCase(String bmdcNumber);
}
