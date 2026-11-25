package com.medibee.identitystaffservice.staff;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class StaffRegistrationService {

    private final StaffAccountStore accountStore;
    private final StaffDocumentStore documentStore;
    private final DocumentStorageService documentStorageService;
    private final PasswordEncoder passwordEncoder;

    public StaffRegistrationService(
            StaffAccountStore accountStore,
            StaffDocumentStore documentStore,
            DocumentStorageService documentStorageService,
            PasswordEncoder passwordEncoder) {
        this.accountStore = accountStore;
        this.documentStore = documentStore;
        this.documentStorageService = documentStorageService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Self-registers a doctor with a mandatory unique BMDC identifier, verification documents,
     * and an initial PENDING status awaiting administrator approval.
     */
    public StaffAccountResponse registerDoctor(DoctorRegistrationRequest request, List<MultipartFile> documents) {
        String normalizedEmail = normalizeEmail(request.email());
        String normalizedBmdc = normalizeBmdc(request.bmdcNumber());

        if (accountStore.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this email is already registered.");
        }
        if (accountStore.existsByBmdcNumberIgnoreCase(normalizedBmdc)) {
            throw new DuplicateResourceException("This BMDC registration number is already registered.");
        }

        UUID staffId = UUID.randomUUID();
        List<StaffDocument> storedDocs = documentStorageService.storeAll(staffId, documents);

        StaffAccount account = new StaffAccount(
                staffId,
                request.fullName().trim(),
                normalizedEmail,
                request.phone().trim(),
                passwordEncoder.encode(request.password()),
                StaffRole.DOCTOR,
                AccountStatus.PENDING,
                normalizedBmdc,
                trimToNull(request.specialization()),
                null,
                Instant.now()
        );

        accountStore.save(account);
        documentStore.saveAll(storedDocs);
        return StaffAccountResponse.from(account, storedDocs);
    }

    /**
     * Self-registers a medical assistant with verification documents and an initial PENDING status.
     */
    public StaffAccountResponse registerAssistant(AssistantRegistrationRequest request, List<MultipartFile> documents) {
        String normalizedEmail = normalizeEmail(request.email());

        if (accountStore.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this email is already registered.");
        }

        UUID staffId = UUID.randomUUID();
        List<StaffDocument> storedDocs = documentStorageService.storeAll(staffId, documents);

        StaffAccount account = new StaffAccount(
                staffId,
                request.fullName().trim(),
                normalizedEmail,
                request.phone().trim(),
                passwordEncoder.encode(request.password()),
                StaffRole.ASSISTANT,
                AccountStatus.PENDING,
                null,
                null,
                trimToNull(request.department()),
                Instant.now()
        );

        accountStore.save(account);
        documentStore.saveAll(storedDocs);
        return StaffAccountResponse.from(account, storedDocs);
    }

    /**
     * Enforces that pending or rejected staff cannot access staff features before approval.
     */
    public StaffWorkspaceResponse accessWorkspace(UUID staffId) {
        StaffAccount account = accountStore.findById(staffId)
                .orElseThrow(() -> new StaffNotFoundException("Staff account not found."));

        ensureActiveStatus(account);

        return new StaffWorkspaceResponse(
                account.getId(),
                account.getFullName(),
                account.getRole(),
                account.getStatus(),
                "Staff workspace access granted."
        );
    }

    /**
     * Verifies staff credentials and ensures only ACTIVE staff can sign in to staff features.
     */
    public StaffAccountResponse verifyStaffCredentials(StaffLoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        StaffAccount account = accountStore.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password."));

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password.");
        }

        ensureActiveStatus(account);

        List<StaffDocument> docs = documentStore.findByStaffAccountId(account.getId());
        return StaffAccountResponse.from(account, docs);
    }

    private void ensureActiveStatus(StaffAccount account) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new StaffAccessDeniedException(
                    "Staff account is " + account.getStatus() + " and cannot access staff features before approval.");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeBmdc(String bmdcNumber) {
        return bmdcNumber.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
