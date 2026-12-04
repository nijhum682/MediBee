package com.medibee.identitystaffservice.directory;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryDirectoryPolicyStore implements DirectoryPolicyStore {

    private final AtomicReference<DirectoryPolicy> policyRef = new AtomicReference<>(
            new DirectoryPolicy(DirectoryPolicy.DEFAULT_KEY, BmdcVisibilityPolicy.SHOW_PUBLIC, Instant.now(), "system"));

    @Override
    public DirectoryPolicy getOrDefault() {
        return policyRef.get();
    }

    @Override
    public DirectoryPolicy save(DirectoryPolicy policy) {
        policyRef.set(policy);
        return policy;
    }
}
