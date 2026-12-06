package com.medibee.identitystaffservice.staff;

import com.medibee.identitystaffservice.auth.AuthAccount;
import com.medibee.identitystaffservice.auth.AuthAccountStore;
import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import com.medibee.identitystaffservice.security.JwtClaims;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DoctorAssignmentService {

    private final StaffAccountStore staffAccountStore;
    private final AuthAccountStore authAccountStore;
    private final StaffDocumentStore documentStore;
    private final DoctorAssignmentStore assignmentStore;
    private final StaffAuditLogStore auditLogStore;

    public DoctorAssignmentService(
            StaffAccountStore staffAccountStore,
            AuthAccountStore authAccountStore,
            StaffDocumentStore documentStore,
            DoctorAssignmentStore assignmentStore,
            StaffAuditLogStore auditLogStore) {
        this.staffAccountStore = staffAccountStore;
        this.authAccountStore = authAccountStore;
        this.documentStore = documentStore;
        this.assignmentStore = assignmentStore;
        this.auditLogStore = auditLogStore;
    }

    public DoctorManagementOverviewResponse getManagementOverview() {
        List<StaffAccount> allStaff = staffAccountStore.findAllOrderByCreatedAtDesc();
        Map<UUID, StaffAccount> staffById = allStaff.stream()
                .collect(Collectors.toMap(StaffAccount::getId, Function.identity()));

        List<DoctorAssistantAssignment> activeAssignments = assignmentStore.findAllActive();
        Map<UUID, DoctorAssistantAssignment> activeByDoctor = activeAssignments.stream()
                .collect(Collectors.toMap(DoctorAssistantAssignment::getDoctorId, Function.identity()));
        Map<UUID, DoctorAssistantAssignment> activeByAssistant = activeAssignments.stream()
                .collect(Collectors.toMap(DoctorAssistantAssignment::getAssistantId, Function.identity()));

        List<DoctorManagementOverviewResponse.DoctorOverviewItem> doctors = allStaff.stream()
                .filter(s -> s.getRole() == StaffRole.DOCTOR)
                .map(doctor -> {
                    DoctorAssistantAssignment active = activeByDoctor.get(doctor.getId());
                    DoctorAssignmentResponse assignmentResponse = active != null
                            ? toResponse(active, staffById)
                            : null;
                    return new DoctorManagementOverviewResponse.DoctorOverviewItem(
                            toStaffResponse(doctor),
                            assignmentResponse);
                })
                .toList();

        List<DoctorManagementOverviewResponse.AssistantOverviewItem> assistants = allStaff.stream()
                .filter(s -> s.getRole() == StaffRole.ASSISTANT)
                .map(assistant -> {
                    DoctorAssistantAssignment active = activeByAssistant.get(assistant.getId());
                    DoctorAssignmentResponse assignmentResponse = active != null
                            ? toResponse(active, staffById)
                            : null;
                    return new DoctorManagementOverviewResponse.AssistantOverviewItem(
                            toStaffResponse(assistant),
                            assignmentResponse);
                })
                .toList();

        Set<UUID> assignedAssistantIds = activeByAssistant.keySet();
        List<StaffAccountResponse> eligibleAssistants = allStaff.stream()
                .filter(s -> s.getRole() == StaffRole.ASSISTANT)
                .filter(s -> s.getStatus() == AccountStatus.ACTIVE)
                .filter(s -> !assignedAssistantIds.contains(s.getId()))
                .map(this::toStaffResponse)
                .toList();

        Set<UUID> assignedDoctorIds = activeByDoctor.keySet();
        List<StaffAccountResponse> eligibleDoctors = allStaff.stream()
                .filter(s -> s.getRole() == StaffRole.DOCTOR)
                .filter(s -> s.getStatus() == AccountStatus.ACTIVE)
                .filter(s -> !assignedDoctorIds.contains(s.getId()))
                .map(this::toStaffResponse)
                .toList();

        return new DoctorManagementOverviewResponse(doctors, assistants, eligibleAssistants, eligibleDoctors);
    }

    public List<StaffAccountResponse> listEligibleAssistants() {
        Set<UUID> assignedAssistantIds = assignmentStore.findAllActive().stream()
                .map(DoctorAssistantAssignment::getAssistantId)
                .collect(Collectors.toSet());

        return staffAccountStore.findAllOrderByCreatedAtDesc().stream()
                .filter(s -> s.getRole() == StaffRole.ASSISTANT)
                .filter(s -> s.getStatus() == AccountStatus.ACTIVE)
                .filter(s -> !assignedAssistantIds.contains(s.getId()))
                .map(this::toStaffResponse)
                .toList();
    }

    public List<StaffAccountResponse> listPendingUnassignedAssistants() {
        Set<UUID> assignedAssistantIds = assignmentStore.findAllActive().stream()
                .map(DoctorAssistantAssignment::getAssistantId)
                .collect(Collectors.toSet());

        return staffAccountStore.findAllOrderByCreatedAtDesc().stream()
                .filter(s -> s.getRole() == StaffRole.ASSISTANT)
                .filter(s -> s.getStatus() == AccountStatus.PENDING || s.getStatus() == AccountStatus.ACTIVE)
                .filter(s -> !assignedAssistantIds.contains(s.getId()))
                .map(this::toStaffResponse)
                .toList();
    }

    @Transactional
    public DoctorAssignmentResponse chooseAssistantForDoctor(UUID assistantId, JwtClaims doctorClaims) {
        if (doctorClaims == null) {
            throw new InvalidStatusTransitionException("Authenticated doctor is required.");
        }
        StaffAccount doctor = findStaffOrThrow(doctorClaims.userId(), "Doctor account not found.");
        if (doctor.getRole() != StaffRole.DOCTOR || doctor.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidStatusTransitionException("Only an active doctor can choose an assistant.");
        }

        StaffAccount assistant = findStaffOrThrow(assistantId, "Assistant account not found.");
        if (assistant.getRole() != StaffRole.ASSISTANT) {
            throw new InvalidStatusTransitionException("Selected staff member is not an ASSISTANT.");
        }
        if (assistant.getStatus() != AccountStatus.PENDING && assistant.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidStatusTransitionException(
                    "Only pending or active unassigned assistants can be selected from this list.");
        }

        DoctorAssistantAssignment existingForAssistant = assignmentStore.findActiveByAssistantId(assistantId).orElse(null);
        if (existingForAssistant != null && !existingForAssistant.getDoctorId().equals(doctor.getId())) {
            throw new AssignmentConflictException("Assistant is already actively assigned to another doctor.");
        }

        Instant now = Instant.now();
        if (assistant.getStatus() == AccountStatus.PENDING) {
            assistant.setStatus(AccountStatus.ACTIVE);
            staffAccountStore.save(assistant);

            authAccountStore.findById(assistant.getId())
                    .or(() -> authAccountStore.findByEmailIgnoreCase(assistant.getEmail()))
                    .ifPresent(auth -> {
                        auth.setStatus(AuthStatus.ACTIVE);
                        authAccountStore.save(auth);
                    });

            auditLogStore.save(new StaffAuditLog(
                    UUID.randomUUID(),
                    assistant.getId(),
                    assistant.getFullName(),
                    assistant.getEmail(),
                    StaffAuditAction.APPROVED,
                    AccountStatus.PENDING,
                    AccountStatus.ACTIVE,
                    "Selected and approved by " + doctor.getFullName(),
                    doctor.getId(),
                    doctor.getFullName(),
                    doctor.getEmail(),
                    now));
        }

        return persistAssignment(
                doctor,
                assistant,
                doctorClaims,
                "Chosen by " + doctor.getFullName() + " from pending requests",
                now);
    }

    @Transactional
    public DoctorAssignmentResponse assignOrReassignAssistant(
            UUID doctorId,
            UUID assistantId,
            String note,
            JwtClaims admin) {
        StaffAccount doctor = findStaffOrThrow(doctorId, "Doctor account not found.");
        if (doctor.getRole() != StaffRole.DOCTOR) {
            throw new InvalidStatusTransitionException("Target account is not a DOCTOR.");
        }
        if (doctor.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidStatusTransitionException(
                    "Doctor must be APPROVED and ACTIVE before receiving an assistant assignment.");
        }

        StaffAccount assistant = findStaffOrThrow(assistantId, "Assistant account not found.");
        if (assistant.getRole() != StaffRole.ASSISTANT) {
            throw new InvalidStatusTransitionException("Selected staff member is not an ASSISTANT.");
        }
        if (assistant.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidStatusTransitionException(
                    "Assistant must be APPROVED and ACTIVE before being assigned to a doctor.");
        }

        return persistAssignment(doctor, assistant, admin, note, Instant.now());
    }

    private DoctorAssignmentResponse persistAssignment(
            StaffAccount doctor,
            StaffAccount assistant,
            JwtClaims actor,
            String note,
            Instant now) {
        UUID doctorId = doctor.getId();
        UUID assistantId = assistant.getId();

        DoctorAssistantAssignment existingForDoctor = assignmentStore.findActiveByDoctorId(doctorId).orElse(null);
        if (existingForDoctor != null && existingForDoctor.getAssistantId().equals(assistantId)) {
            return DoctorAssignmentResponse.from(existingForDoctor, doctor, assistant);
        }

        DoctorAssistantAssignment existingForAssistant = assignmentStore.findActiveByAssistantId(assistantId).orElse(null);
        if (existingForAssistant != null && !existingForAssistant.getDoctorId().equals(doctorId)) {
            throw new AssignmentConflictException(
                    "Assistant is already actively assigned to another doctor.");
        }

        boolean isReassignment = existingForDoctor != null;
        if (isReassignment) {
            existingForDoctor.deactivate(now);
            assignmentStore.saveAndFlush(existingForDoctor);
        }

        String cleanNote = trimToNull(note);
        DoctorAssistantAssignment created = DoctorAssistantAssignment.createActive(
                doctorId,
                assistantId,
                actor.userId(),
                cleanNote != null ? cleanNote : (isReassignment
                        ? "Reassigned to assistant " + assistant.getFullName()
                        : "Assigned to assistant " + assistant.getFullName()),
                now);

        try {
            DoctorAssistantAssignment saved = assignmentStore.saveAndFlush(created);
            auditLogStore.save(new StaffAuditLog(
                    UUID.randomUUID(),
                    doctor.getId(),
                    doctor.getFullName(),
                    doctor.getEmail(),
                    isReassignment ? StaffAuditAction.ASSISTANT_REASSIGNED : StaffAuditAction.ASSISTANT_ASSIGNED,
                    doctor.getStatus(),
                    doctor.getStatus(),
                    saved.getNote(),
                    actor.userId(),
                    actor.fullName(),
                    actor.email(),
                    now));
            return DoctorAssignmentResponse.from(saved, doctor, assistant);
        } catch (DataIntegrityViolationException ex) {
            throw new AssignmentConflictException(
                    "Concurrent assignment conflict: doctor or assistant is already actively assigned.");
        }
    }

    @Transactional
    public DoctorAssignmentResponse unassignDoctor(UUID doctorId, String note, JwtClaims admin) {
        StaffAccount doctor = findStaffOrThrow(doctorId, "Doctor account not found.");
        DoctorAssistantAssignment active = assignmentStore.findActiveByDoctorId(doctorId)
                .orElseThrow(() -> new AssignmentNotFoundException("Doctor does not have an active assistant assignment."));
        return performUnassign(active, doctor, findStaffOrThrow(active.getAssistantId(), "Assistant account not found."), note, admin);
    }

    @Transactional
    public DoctorAssignmentResponse unassignAssistant(UUID assistantId, String note, JwtClaims admin) {
        StaffAccount assistant = findStaffOrThrow(assistantId, "Assistant account not found.");
        DoctorAssistantAssignment active = assignmentStore.findActiveByAssistantId(assistantId)
                .orElseThrow(() -> new AssignmentNotFoundException("Assistant is not currently assigned to any doctor."));
        return performUnassign(active, findStaffOrThrow(active.getDoctorId(), "Doctor account not found."), assistant, note, admin);
    }

    public DoctorAssignmentResponse getActiveAssignmentByDoctor(UUID doctorId) {
        DoctorAssistantAssignment active = assignmentStore.findActiveByDoctorId(doctorId)
                .orElseThrow(() -> new AssignmentNotFoundException("No active assistant assignment found for doctor."));
        StaffAccount doctor = findStaffOrThrow(active.getDoctorId(), "Doctor account not found.");
        StaffAccount assistant = findStaffOrThrow(active.getAssistantId(), "Assistant account not found.");
        return DoctorAssignmentResponse.from(active, doctor, assistant);
    }

    public DoctorAssignmentResponse getActiveAssignmentByAssistant(UUID assistantId) {
        DoctorAssistantAssignment active = assignmentStore.findActiveByAssistantId(assistantId)
                .orElseThrow(() -> new AssignmentNotFoundException("No active doctor assignment found for assistant."));
        StaffAccount doctor = findStaffOrThrow(active.getDoctorId(), "Doctor account not found.");
        StaffAccount assistant = findStaffOrThrow(active.getAssistantId(), "Assistant account not found.");
        return DoctorAssignmentResponse.from(active, doctor, assistant);
    }

    public List<DoctorAssignmentResponse> listAllActiveAssignments() {
        Map<UUID, StaffAccount> staffById = staffAccountStore.findAllOrderByCreatedAtDesc().stream()
                .collect(Collectors.toMap(StaffAccount::getId, Function.identity()));
        return assignmentStore.findAllActive().stream()
                .map(assignment -> toResponse(assignment, staffById))
                .toList();
    }

    public DoctorAssignmentResponse getMyAssignment(JwtClaims staff) {
        if (staff.role() == AuthRole.DOCTOR) {
            return getActiveAssignmentByDoctor(staff.userId());
        }
        if (staff.role() == AuthRole.ASSISTANT) {
            return getActiveAssignmentByAssistant(staff.userId());
        }
        throw new InvalidStatusTransitionException("Only doctors and assistants have assignments.");
    }

    private DoctorAssignmentResponse performUnassign(
            DoctorAssistantAssignment active,
            StaffAccount doctor,
            StaffAccount assistant,
            String note,
            JwtClaims admin) {
        Instant now = Instant.now();
        active.deactivate(now);
        DoctorAssistantAssignment saved = assignmentStore.saveAndFlush(active);
        String cleanNote = trimToNull(note);
        auditLogStore.save(new StaffAuditLog(
                UUID.randomUUID(),
                doctor.getId(),
                doctor.getFullName(),
                doctor.getEmail(),
                StaffAuditAction.ASSISTANT_UNASSIGNED,
                doctor.getStatus(),
                doctor.getStatus(),
                cleanNote != null ? cleanNote : "Unassigned assistant " + assistant.getFullName(),
                admin.userId(),
                admin.fullName(),
                admin.email(),
                now));
        return DoctorAssignmentResponse.from(saved, doctor, assistant);
    }

    private DoctorAssignmentResponse toResponse(
            DoctorAssistantAssignment assignment,
            Map<UUID, StaffAccount> staffById) {
        StaffAccount doctor = staffById.get(assignment.getDoctorId());
        StaffAccount assistant = staffById.get(assignment.getAssistantId());
        if (doctor == null || assistant == null) {
            throw new StaffNotFoundException("Referenced staff account not found.");
        }
        return DoctorAssignmentResponse.from(assignment, doctor, assistant);
    }

    private StaffAccountResponse toStaffResponse(StaffAccount account) {
        return StaffAccountResponse.from(account, documentStore.findByStaffAccountId(account.getId()));
    }

    private StaffAccount findStaffOrThrow(UUID id, String message) {
        return staffAccountStore.findById(id)
                .orElseThrow(() -> new StaffNotFoundException(message));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
