package com.medibee.identitystaffservice.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!local")
public class JpaAuthAccountStore implements AuthAccountStore {

    private final AuthAccountJpaRepository repository;

    public JpaAuthAccountStore(AuthAccountJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<AuthAccount> findByEmailIgnoreCase(String email) {
        return repository.findByEmailIgnoreCase(email);
    }

    @Override
    public Optional<AuthAccount> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public AuthAccount save(AuthAccount account) {
        return repository.save(account);
    }
}
