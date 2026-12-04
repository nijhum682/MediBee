package com.medibee.identitystaffservice.directory;

import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaDirectoryPolicyStore implements DirectoryPolicyStore {

    private final DirectoryPolicyJpaRepository repository;

    public JpaDirectoryPolicyStore(DirectoryPolicyJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public DirectoryPolicy getOrDefault() {
        return repository.findById(DirectoryPolicy.DEFAULT_KEY)
                .orElseGet(() -> repository.save(new DirectoryPolicy(
                        DirectoryPolicy.DEFAULT_KEY,
                        BmdcVisibilityPolicy.SHOW_PUBLIC,
                        Instant.now(),
                        "system")));
    }

    @Override
    public DirectoryPolicy save(DirectoryPolicy policy) {
        return repository.save(policy);
    }
}
