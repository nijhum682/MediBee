package com.medibee.identitystaffservice.directory;

public interface DirectoryPolicyStore {
    DirectoryPolicy getOrDefault();

    DirectoryPolicy save(DirectoryPolicy policy);
}
