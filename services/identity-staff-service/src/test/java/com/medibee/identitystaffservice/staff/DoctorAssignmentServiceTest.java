package com.medibee.identitystaffservice.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.identitystaffservice.auth.AuthAccountStore;
import com.medibee.identitystaffservice.auth.AuthRole;
import com.medibee.identitystaffservice.auth.AuthStatus;
import com.medibee.identitystaffservice.security.JwtClaims;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DoctorAssignmentServiceTest {

    @Mock
    private StaffAccountStore staffAccountStore;
    @Mock
    private AuthAccountStore authAccountStore;
    @Mock
    private StaffDocumentStore documentStore;
    @Mock
    private DoctorAssignmentStore assignmentStore;
    @Mock
    private StaffAuditLogStore auditLogStore;

    private DoctorAssignmentService service;

    @BeforeEach
    void setUp() {
        service = new DoctorAssignmentService(staffAccountStore, authAccountStore, documentStore, assignmentStore, auditLogStore);
    }

    @Test
    void listPendingUnassignedAssistantsIncludesPendingAndActiveUnassignedOnly() {
        StaffAccount pendingUnassigned = staff(StaffRole.ASSISTANT, AccountStatus.PENDING);
        StaffAccount activeUnassigned = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        StaffAccount activeAssigned = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        StaffAccount suspended = staff(StaffRole.ASSISTANT, AccountStatus.SUSPENDED);
        DoctorAssistantAssignment assignment = DoctorAssistantAssignment.createActive(
                UUID.randomUUID(), activeAssigned.getId(), UUID.randomUUID(), "note", Instant.now());

        when(assignmentStore.findAllActive()).thenReturn(List.of(assignment));
        when(staffAccountStore.findAllOrderByCreatedAtDesc()).thenReturn(List.of(pendingUnassigned, activeUnassigned, activeAssigned, suspended));

        List<StaffAccountResponse> result = service.listPendingUnassignedAssistants();

        assertEquals(2, result.size());
        assertTrue(result.stream().anyMatch(r -> r.id().equals(pendingUnassigned.getId())));
        assertTrue(result.stream().anyMatch(r -> r.id().equals(activeUnassigned.getId())));
    }

    @Test
    void chooseAssistantApprovesPendingAssistantAndAssignsToDoctor() {
        StaffAccount doctor = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        StaffAccount assistant = staff(StaffRole.ASSISTANT, AccountStatus.PENDING);
        JwtClaims doctorClaims = new JwtClaims(doctor.getId(), doctor.getEmail(), doctor.getFullName(), AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));

        when(staffAccountStore.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        when(staffAccountStore.findById(assistant.getId())).thenReturn(Optional.of(assistant));
        when(assignmentStore.findActiveByAssistantId(assistant.getId())).thenReturn(Optional.empty());
        when(assignmentStore.findActiveByDoctorId(doctor.getId())).thenReturn(Optional.empty());
        when(authAccountStore.findById(assistant.getId())).thenReturn(Optional.empty());
        when(authAccountStore.findByEmailIgnoreCase(assistant.getEmail())).thenReturn(Optional.empty());
        when(assignmentStore.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        DoctorAssignmentResponse resp = service.chooseAssistantForDoctor(assistant.getId(), doctorClaims);

        assertEquals(AccountStatus.ACTIVE, assistant.getStatus());
        assertEquals(doctor.getId(), resp.doctorId());
        assertEquals(assistant.getId(), resp.assistantId());
        verify(auditLogStore, times(2)).save(any());
    }

    @Test
    void chooseAssistantAssignsAlreadyActiveAssistantWithoutAuditTransition() {
        StaffAccount doctor = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        StaffAccount assistant = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        JwtClaims doctorClaims = new JwtClaims(doctor.getId(), doctor.getEmail(), doctor.getFullName(), AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));

        when(staffAccountStore.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        when(staffAccountStore.findById(assistant.getId())).thenReturn(Optional.of(assistant));
        when(assignmentStore.findActiveByAssistantId(assistant.getId())).thenReturn(Optional.empty());
        when(assignmentStore.findActiveByDoctorId(doctor.getId())).thenReturn(Optional.empty());
        when(assignmentStore.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        DoctorAssignmentResponse resp = service.chooseAssistantForDoctor(assistant.getId(), doctorClaims);

        assertEquals(assistant.getId(), resp.assistantId());
        verify(auditLogStore, times(1)).save(any());
    }

    @Test
    void chooseAssistantThrowsConflictWhenAssignedToAnotherDoctor() {
        StaffAccount doctor = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        StaffAccount assistant = staff(StaffRole.ASSISTANT, AccountStatus.ACTIVE);
        JwtClaims doctorClaims = new JwtClaims(doctor.getId(), doctor.getEmail(), doctor.getFullName(), AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));
        DoctorAssistantAssignment other = DoctorAssistantAssignment.createActive(
                UUID.randomUUID(), assistant.getId(), UUID.randomUUID(), "note", Instant.now());

        when(staffAccountStore.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        when(staffAccountStore.findById(assistant.getId())).thenReturn(Optional.of(assistant));
        when(assignmentStore.findActiveByAssistantId(assistant.getId())).thenReturn(Optional.of(other));

        assertThrows(AssignmentConflictException.class,
                () -> service.chooseAssistantForDoctor(assistant.getId(), doctorClaims));
    }

    @Test
    void chooseAssistantRejectsSuspendedAssistant() {
        StaffAccount doctor = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        StaffAccount assistant = staff(StaffRole.ASSISTANT, AccountStatus.SUSPENDED);
        JwtClaims doctorClaims = new JwtClaims(doctor.getId(), doctor.getEmail(), doctor.getFullName(), AuthRole.DOCTOR, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));

        when(staffAccountStore.findById(doctor.getId())).thenReturn(Optional.of(doctor));
        when(staffAccountStore.findById(assistant.getId())).thenReturn(Optional.of(assistant));

        assertThrows(InvalidStatusTransitionException.class,
                () -> service.chooseAssistantForDoctor(assistant.getId(), doctorClaims));
    }

    @Test
    void assignOrReassignRequiresActiveDoctorAndActiveAssistant() {
        StaffAccount pendingDoc = staff(StaffRole.DOCTOR, AccountStatus.PENDING);
        StaffAccount activeDoc = staff(StaffRole.DOCTOR, AccountStatus.ACTIVE);
        StaffAccount pendingAsst = staff(StaffRole.ASSISTANT, AccountStatus.PENDING);
        JwtClaims admin = new JwtClaims(UUID.randomUUID(), "admin@medibee.local", "Admin", AuthRole.ADMIN, AuthStatus.ACTIVE, Instant.now().plusSeconds(3600));

        when(staffAccountStore.findById(pendingDoc.getId())).thenReturn(Optional.of(pendingDoc));
        assertThrows(InvalidStatusTransitionException.class,
                () -> service.assignOrReassignAssistant(pendingDoc.getId(), pendingAsst.getId(), "note", admin));

        when(staffAccountStore.findById(activeDoc.getId())).thenReturn(Optional.of(activeDoc));
        when(staffAccountStore.findById(pendingAsst.getId())).thenReturn(Optional.of(pendingAsst));
        assertThrows(InvalidStatusTransitionException.class,
                () -> service.assignOrReassignAssistant(activeDoc.getId(), pendingAsst.getId(), "note", admin));
    }

    private StaffAccount staff(StaffRole role, AccountStatus status) {
        UUID id = UUID.randomUUID();
        return new StaffAccount(id, "User " + id.toString().substring(0, 4), id + "@medibee.local", "+88017", "hash", role, status, null, "Medicine", "Medicine", Instant.now());
    }
}
