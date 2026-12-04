package com.medibee.identitystaffservice.auth;

import java.util.Optional;
import java.util.UUID;

public interface AuthAccountStore {

    Optional<AuthAccount> findByEmailIgnoreCase(String email);

    Optional<AuthAccount> findById(UUID id);

    AuthAccount save(AuthAccount account);
}
