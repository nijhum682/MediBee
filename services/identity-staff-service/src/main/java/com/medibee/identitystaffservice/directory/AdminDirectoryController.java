package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.directory.DirectoryDtos.AdminDoctorDirectoryItem;
import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateDepartmentRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateScheduleSlotRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DepartmentResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DirectoryPolicyResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorScheduleSlotResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorSelfProfileResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDepartmentRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDirectoryPolicyRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.UpdateDoctorProfileRequest;
import com.medibee.identitystaffservice.security.JwtClaims;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDirectoryController {

    private final DoctorDirectoryService directoryService;

    public AdminDirectoryController(DoctorDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/departments")
    public List<DepartmentResponse> listAllDepartments() {
        return directoryService.listDepartments(true);
    }

    @PostMapping("/departments")
    public ResponseEntity<DepartmentResponse> createDepartment(
            @Valid @RequestBody CreateDepartmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(directoryService.createDepartment(request));
    }

    @PatchMapping("/departments/{id}")
    public DepartmentResponse updateDepartment(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDepartmentRequest request) {
        return directoryService.updateDepartment(id, request);
    }

    @GetMapping("/directory/policy")
    public DirectoryPolicyResponse getDirectoryPolicy() {
        return directoryService.getDirectoryPolicy();
    }

    @PutMapping("/directory/policy")
    public DirectoryPolicyResponse updateDirectoryPolicy(
            @Valid @RequestBody UpdateDirectoryPolicyRequest request,
            @AuthenticationPrincipal JwtClaims admin) {
        return directoryService.updateDirectoryPolicy(request.bmdcVisibility(), admin);
    }

    @GetMapping("/doctors")
    public List<AdminDoctorDirectoryItem> listDoctors() {
        return directoryService.listAllDoctorsForAdmin();
    }

    @GetMapping("/doctors/{doctorId}")
    public DoctorSelfProfileResponse getDoctorDirectoryProfile(@PathVariable UUID doctorId) {
        return directoryService.getDoctorSelfProfile(doctorId);
    }

    @PutMapping("/doctors/{doctorId}/profile")
    public DoctorSelfProfileResponse updateDoctorProfile(
            @PathVariable UUID doctorId,
            @Valid @RequestBody UpdateDoctorProfileRequest request) {
        return directoryService.updateDoctorProfile(doctorId, request);
    }

    @PostMapping("/doctors/{doctorId}/schedules")
    public ResponseEntity<DoctorScheduleSlotResponse> addDoctorSchedule(
            @PathVariable UUID doctorId,
            @Valid @RequestBody CreateScheduleSlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(directoryService.addScheduleSlot(doctorId, request));
    }

    @PatchMapping("/doctors/{doctorId}/schedules/{slotId}/toggle")
    public DoctorScheduleSlotResponse toggleDoctorSchedule(
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId) {
        return directoryService.toggleScheduleSlot(doctorId, slotId);
    }

    @DeleteMapping("/doctors/{doctorId}/schedules/{slotId}")
    public ResponseEntity<Void> deleteDoctorSchedule(
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId) {
        directoryService.deleteScheduleSlot(doctorId, slotId);
        return ResponseEntity.noContent().build();
    }
}
