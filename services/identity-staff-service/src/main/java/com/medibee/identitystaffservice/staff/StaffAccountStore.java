package com.medibee.identitystaffservice.staff;

import java.util.Optional;
import java.util.UUID;

public interface StaffAccountStore {
    StaffAccount save(StaffAccount account);

    Optional<StaffAccount> findById(UUID id);

    Optional<StaffAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByBmdcNumberIgnoreCase(String bmdcNumber);
}
