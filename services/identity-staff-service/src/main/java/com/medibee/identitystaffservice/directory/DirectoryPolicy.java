package com.medibee.identitystaffservice.directory;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "directory_policies")
public class DirectoryPolicy {

    public static final String DEFAULT_KEY = "DEFAULT";

    @Id
    @Column(length = 40)
    private String policyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BmdcVisibilityPolicy bmdcVisibility;

    @Column(nullable = false)
    private Instant updatedAt;

    @Column(length = 255)
    private String updatedByEmail;

    protected DirectoryPolicy() {
    }

    public DirectoryPolicy(
            String policyKey,
            BmdcVisibilityPolicy bmdcVisibility,
            Instant updatedAt,
            String updatedByEmail) {
        this.policyKey = policyKey;
        this.bmdcVisibility = bmdcVisibility;
        this.updatedAt = updatedAt;
        this.updatedByEmail = updatedByEmail;
    }

    public String getPolicyKey() {
        return policyKey;
    }

    public BmdcVisibilityPolicy getBmdcVisibility() {
        return bmdcVisibility;
    }

    public void setBmdcVisibility(BmdcVisibilityPolicy bmdcVisibility) {
        this.bmdcVisibility = bmdcVisibility;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getUpdatedByEmail() {
        return updatedByEmail;
    }

    public void setUpdatedByEmail(String updatedByEmail) {
        this.updatedByEmail = updatedByEmail;
    }
}
