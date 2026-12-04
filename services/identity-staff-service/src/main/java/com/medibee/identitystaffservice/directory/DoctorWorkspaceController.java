package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateScheduleSlotRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorScheduleSlotResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorSelfProfileResponse;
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
@RequestMapping("/api/v1/identity/staff/me")
@PreAuthorize("hasRole('DOCTOR')")
public class DoctorWorkspaceController {

    private final DoctorDirectoryService directoryService;

    public DoctorWorkspaceController(DoctorDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/profile")
    public DoctorSelfProfileResponse getMyProfile(@AuthenticationPrincipal JwtClaims doctor) {
        return directoryService.getDoctorSelfProfile(doctor.userId());
    }

    @PutMapping("/profile")
    public DoctorSelfProfileResponse updateMyProfile(
            @AuthenticationPrincipal JwtClaims doctor,
            @Valid @RequestBody UpdateDoctorProfileRequest request) {
        return directoryService.updateDoctorProfile(doctor.userId(), request);
    }

    @GetMapping("/schedules")
    public List<DoctorScheduleSlotResponse> getMySchedules(@AuthenticationPrincipal JwtClaims doctor) {
        return directoryService.listDoctorSchedules(doctor.userId());
    }

    @PostMapping("/schedules")
    public ResponseEntity<DoctorScheduleSlotResponse> addMySchedule(
            @AuthenticationPrincipal JwtClaims doctor,
            @Valid @RequestBody CreateScheduleSlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(directoryService.addScheduleSlot(doctor.userId(), request));
    }

    @PatchMapping("/schedules/{slotId}/toggle")
    public DoctorScheduleSlotResponse toggleMySchedule(
            @AuthenticationPrincipal JwtClaims doctor,
            @PathVariable UUID slotId) {
        return directoryService.toggleScheduleSlot(doctor.userId(), slotId);
    }

    @DeleteMapping("/schedules/{slotId}")
    public ResponseEntity<Void> deleteMySchedule(
            @AuthenticationPrincipal JwtClaims doctor,
            @PathVariable UUID slotId) {
        directoryService.deleteScheduleSlot(doctor.userId(), slotId);
        return ResponseEntity.noContent().build();
    }
}
