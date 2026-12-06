package com.medibee.identitystaffservice.directory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateDepartmentRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DepartmentResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDepartmentRequest;
import com.medibee.identitystaffservice.staff.StaffAccountStore;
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
class DoctorDirectoryServiceTest {

    @Mock
    private StaffAccountStore staffAccountStore;
    @Mock
    private DepartmentStore departmentStore;
    @Mock
    private DirectoryPolicyStore policyStore;
    @Mock
    private DoctorProfileStore profileStore;
    @Mock
    private DoctorScheduleStore scheduleStore;

    private DoctorDirectoryService service;

    @BeforeEach
    void setUp() {
        service = new DoctorDirectoryService(staffAccountStore, departmentStore, policyStore, profileStore, scheduleStore);
    }

    @Test
    void listDepartmentsQueriesActiveOrAllBasedOnFlag() {
        Department dept = new Department(UUID.randomUUID(), "Cardiology", "CARD", "Heart", true, Instant.now());
        when(departmentStore.findAllActiveOrderByNameAsc()).thenReturn(List.of(dept));
        when(departmentStore.findAllOrderByNameAsc()).thenReturn(List.of(dept));

        assertEquals(1, service.listDepartments(false).size());
        verify(departmentStore).findAllActiveOrderByNameAsc();

        assertEquals(1, service.listDepartments(true).size());
        verify(departmentStore).findAllOrderByNameAsc();
    }

    @Test
    void createDepartmentNormalizesCodeAndSaves() {
        when(departmentStore.existsByNameIgnoreCase("Neurology")).thenReturn(false);
        when(departmentStore.existsByCodeIgnoreCase("NEURO")).thenReturn(false);
        when(departmentStore.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DepartmentResponse resp = service.createDepartment(new CreateDepartmentRequest(" Neurology ", " neuro ", " Brain care "));

        assertEquals("Neurology", resp.name());
        assertEquals("NEURO", resp.code());
        assertEquals("Brain care", resp.description());
    }

    @Test
    void createDepartmentRejectsDuplicateName() {
        when(departmentStore.existsByNameIgnoreCase("Cardiology")).thenReturn(true);

        assertThrows(DirectoryConflictException.class,
                () -> service.createDepartment(new CreateDepartmentRequest("Cardiology", "CARD", null)));
    }

    @Test
    void createDepartmentRejectsDuplicateCode() {
        when(departmentStore.existsByNameIgnoreCase("Cardiology")).thenReturn(false);
        when(departmentStore.existsByCodeIgnoreCase("CARD")).thenReturn(true);

        assertThrows(DirectoryConflictException.class,
                () -> service.createDepartment(new CreateDepartmentRequest("Cardiology", "card", null)));
    }

    @Test
    void updateDepartmentThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(departmentStore.findById(id)).thenReturn(Optional.empty());

        assertThrows(DirectoryNotFoundException.class,
                () -> service.updateDepartment(id, new UpdateDepartmentRequest("Cardiology", "CARD", "desc", true)));
    }

    @Test
    void updateDepartmentUpdatesFieldsAndPersists() {
        UUID id = UUID.randomUUID();
        Department existing = new Department(id, "Old Name", "OLD", "old", true, Instant.now());
        when(departmentStore.findById(id)).thenReturn(Optional.of(existing));
        when(departmentStore.existsByNameIgnoreCase("New Name")).thenReturn(false);
        when(departmentStore.existsByCodeIgnoreCase("NEW")).thenReturn(false);
        when(departmentStore.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DepartmentResponse resp = service.updateDepartment(id, new UpdateDepartmentRequest("New Name", "new", "Updated", false));

        assertEquals("New Name", resp.name());
        assertEquals("NEW", resp.code());
        assertEquals(false, resp.active());
    }
}
