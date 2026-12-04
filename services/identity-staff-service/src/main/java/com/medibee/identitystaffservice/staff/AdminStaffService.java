package com.medibee.identitystaffservice.staff;

import com.medibee.identitystaffservice.auth.AuthAccount;
import com.medibee.identitystaffservice.auth.AuthAccountStore;
import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import com.medibee.identitystaffservice.security.JwtClaims;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AdminStaffService {

    private final StaffAccountStore staffAccountStore;
    private final AuthAccountStore authAccountStore;
    private final StaffDocumentStore documentStore;
    private final StaffAuditLogStore auditLogStore;
    private final PasswordEncoder passwordEncoder;

    public AdminStaffService(
            StaffAccountStore staffAccountStore,
            AuthAccountStore authAccountStore,
            StaffDocumentStore documentStore,
            StaffAuditLogStore auditLogStore,
            PasswordEncoder passwordEncoder) {
        this.staffAccountStore = staffAccountStore;
        this.authAccountStore = authAccountStore;
        this.documentStore = documentStore;
        this.auditLogStore = auditLogStore;
        this.passwordEncoder = passwordEncoder;
    }

    public AdminStaffListResponse listStaff(AccountStatus statusFilter, StaffRole roleFilter) {
        List<StaffAccount> all = staffAccountStore.findAllOrderByCreatedAtDesc();
        AdminStaffListResponse.StaffCounts counts = computeCounts(all);

        List<StaffAccountResponse> filtered = all.stream()
                .filter(account -> statusFilter == null || account.getStatus() == statusFilter)
                .filter(account -> roleFilter == null || account.getRole() == roleFilter)
                .map(account -> StaffAccountResponse.from(
                        account,
                        documentStore.findByStaffAccountId(account.getId())))
                .toList();

        return new AdminStaffListResponse(filtered, counts);
    }

    public AdminStaffListResponse.StaffCounts getCounts() {
        return computeCounts(staffAccountStore.findAllOrderByCreatedAtDesc());
    }

    public AdminStaffDetailResponse getStaffDetail(UUID staffId) {
        StaffAccount account = findStaffOrThrow(staffId);
        List<StaffDocument> docs = documentStore.findByStaffAccountId(staffId);
        List<StaffAuditLogResponse> logs = auditLogStore.findByStaffAccountIdOrderByOccurredAtDesc(staffId)
                .stream()
                .map(StaffAuditLogResponse::from)
                .toList();
        return new AdminStaffDetailResponse(StaffAccountResponse.from(account, docs), logs);
    }

    public AdminStaffDetailResponse approveStaff(UUID staffId, String note, JwtClaims admin) {
        StaffAccount account = findStaffOrThrow(staffId);
        AccountStatus previous = account.getStatus();
        if (previous == AccountStatus.ACTIVE) {
            throw new InvalidStatusTransitionException("Staff account is already ACTIVE.");
        }
        String cleanNote = trimToNull(note);
        if (cleanNote == null) {
            cleanNote = "Application approved after credential verification.";
        }
        return applyStatusChange(account, AccountStatus.ACTIVE, StaffAuditAction.APPROVED, cleanNote, admin);
    }

    public AdminStaffDetailResponse rejectStaff(UUID staffId, String reason, JwtClaims admin) {
        StaffAccount account = findStaffOrThrow(staffId);
        AccountStatus previous = account.getStatus();
        if (previous != AccountStatus.PENDING) {
            throw new InvalidStatusTransitionException("Only PENDING staff accounts can be rejected.");
        }
        String cleanReason = trimToNull(reason);
        if (cleanReason == null) {
            throw new InvalidStatusTransitionException("A rejection reason is required.");
        }
        return applyStatusChange(account, AccountStatus.REJECTED, StaffAuditAction.REJECTED, cleanReason, admin);
    }

    public AdminStaffDetailResponse updateStatus(
            UUID staffId,
            AccountStatus targetStatus,
            String reason,
            JwtClaims admin) {
        if (targetStatus == null || targetStatus == AccountStatus.PENDING) {
            throw new InvalidStatusTransitionException("Target status must be ACTIVE, SUSPENDED, or REJECTED.");
        }
        StaffAccount account = findStaffOrThrow(staffId);
        AccountStatus previous = account.getStatus();
        if (previous == targetStatus) {
            throw new InvalidStatusTransitionException("Staff account is already " + targetStatus + ".");
        }

        String cleanReason = trimToNull(reason);
        if ((targetStatus == AccountStatus.SUSPENDED || targetStatus == AccountStatus.REJECTED)
                && cleanReason == null) {
            throw new InvalidStatusTransitionException("A reason is required when setting status to " + targetStatus + ".");
        }

        StaffAuditAction action = switch (targetStatus) {
            case ACTIVE -> previous == AccountStatus.PENDING ? StaffAuditAction.APPROVED : StaffAuditAction.REACTIVATED;
            case SUSPENDED -> StaffAuditAction.SUSPENDED;
            case REJECTED -> StaffAuditAction.REJECTED;
            case PENDING -> throw new InvalidStatusTransitionException("Cannot transition back to PENDING.");
        };

        if (cleanReason == null) {
            cleanReason = "Status updated to " + targetStatus + ".";
        }
        return applyStatusChange(account, targetStatus, action, cleanReason, admin);
    }

    public AdminStaffDetailResponse createStaffByAdmin(AdminCreateStaffRequest request, JwtClaims admin) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (staffAccountStore.existsByEmailIgnoreCase(normalizedEmail)
                || authAccountStore.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            throw new DuplicateResourceException("An account with this email is already registered.");
        }

        String normalizedBmdc = trimToNull(request.bmdcNumber());
        if (normalizedBmdc != null) {
            normalizedBmdc = normalizedBmdc.toUpperCase(Locale.ROOT);
        }

        if (request.role() == StaffRole.DOCTOR) {
            if (normalizedBmdc == null) {
                throw new InvalidStatusTransitionException("BMDC registration number is required for doctors.");
            }
            if (staffAccountStore.existsByBmdcNumberIgnoreCase(normalizedBmdc)) {
                throw new DuplicateResourceException("This BMDC registration number is already registered.");
            }
        } else {
            normalizedBmdc = null;
        }

        AccountStatus initialStatus = request.status() != null ? request.status() : AccountStatus.ACTIVE;
        if (initialStatus != AccountStatus.ACTIVE && initialStatus != AccountStatus.PENDING) {
            throw new InvalidStatusTransitionException("Admin-created staff accounts must start as ACTIVE or PENDING.");
        }

        UUID staffId = UUID.randomUUID();
        Instant now = Instant.now();
        String passwordHash = passwordEncoder.encode(request.password());

        StaffAccount account = new StaffAccount(
                staffId,
                request.fullName().trim(),
                normalizedEmail,
                request.phone().trim(),
                passwordHash,
                request.role(),
                initialStatus,
                normalizedBmdc,
                request.role() == StaffRole.DOCTOR ? trimToNull(request.specialization()) : null,
                request.role() == StaffRole.ASSISTANT ? trimToNull(request.department()) : null,
                now
        );

        staffAccountStore.save(account);
        authAccountStore.save(new AuthAccount(
                staffId,
                account.getFullName(),
                account.getEmail(),
                account.getPhone(),
                passwordHash,
                toAuthRole(account.getRole()),
                toAuthStatus(initialStatus),
                now
        ));

        String note = trimToNull(request.note());
        if (note == null) {
            note = "Staff account created by administrator with " + initialStatus + " status.";
        }

        auditLogStore.save(new StaffAuditLog(
                UUID.randomUUID(),
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                StaffAuditAction.CREATED_BY_ADMIN,
                null,
                initialStatus,
                note,
                admin.userId(),
                admin.email(),
                admin.fullName(),
                now
        ));

        return getStaffDetail(account.getId());
    }

    public List<StaffAuditLogResponse> listAuditLogs() {
        return auditLogStore.findAllOrderByOccurredAtDesc().stream()
                .map(StaffAuditLogResponse::from)
                .toList();
    }

    private AdminStaffDetailResponse applyStatusChange(
            StaffAccount account,
            AccountStatus newStatus,
            StaffAuditAction action,
            String reason,
            JwtClaims admin) {
        AccountStatus previousStatus = account.getStatus();
        account.setStatus(newStatus);
        staffAccountStore.save(account);

        syncAuthAccount(account, newStatus);

        auditLogStore.save(new StaffAuditLog(
                UUID.randomUUID(),
                account.getId(),
                account.getEmail(),
                account.getFullName(),
                action,
                previousStatus,
                newStatus,
                reason,
                admin.userId(),
                admin.email(),
                admin.fullName(),
                Instant.now()
        ));

        return getStaffDetail(account.getId());
    }

    private void syncAuthAccount(StaffAccount staffAccount, AccountStatus newStatus) {
        AuthStatus authStatus = toAuthStatus(newStatus);
        AuthAccount authAccount = authAccountStore.findById(staffAccount.getId())
                .or(() -> authAccountStore.findByEmailIgnoreCase(staffAccount.getEmail()))
                .orElse(null);

        if (authAccount != null) {
            authAccount.setStatus(authStatus);
            authAccountStore.save(authAccount);
        } else {
            authAccountStore.save(new AuthAccount(
                    staffAccount.getId(),
                    staffAccount.getFullName(),
                    staffAccount.getEmail(),
                    staffAccount.getPhone(),
                    staffAccount.getPasswordHash(),
                    toAuthRole(staffAccount.getRole()),
                    authStatus,
                    staffAccount.getCreatedAt()
            ));
        }
    }

    private StaffAccount findStaffOrThrow(UUID staffId) {
        return staffAccountStore.findById(staffId)
                .orElseThrow(() -> new StaffNotFoundException("Staff account not found."));
    }

    private static AdminStaffListResponse.StaffCounts computeCounts(List<StaffAccount> all) {
        long pending = 0;
        long active = 0;
        long suspended = 0;
        long rejected = 0;
        for (StaffAccount account : all) {
            switch (account.getStatus()) {
                case PENDING -> pending++;
                case ACTIVE -> active++;
                case SUSPENDED -> suspended++;
                case REJECTED -> rejected++;
            }
        }
        return new AdminStaffListResponse.StaffCounts(all.size(), pending, active, suspended, rejected);
    }

    private static AuthRole toAuthRole(StaffRole role) {
        return switch (role) {
            case DOCTOR -> AuthRole.DOCTOR;
            case ASSISTANT -> AuthRole.ASSISTANT;
        };
    }

    private static AuthStatus toAuthStatus(AccountStatus status) {
        return switch (status) {
            case PENDING -> AuthStatus.PENDING;
            case ACTIVE -> AuthStatus.ACTIVE;
            case SUSPENDED -> AuthStatus.SUSPENDED;
            case REJECTED -> AuthStatus.REJECTED;
        };
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
