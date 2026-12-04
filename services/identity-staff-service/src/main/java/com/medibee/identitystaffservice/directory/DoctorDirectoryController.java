package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.directory.DirectoryDtos.DepartmentResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorSchedulesResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorStatusResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.PublicDoctorProfileResponse;
import com.medibee.identitystaffservice.directory.DirectoryDtos.PublicDoctorSummaryResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity")
public class DoctorDirectoryController {

    private final DoctorDirectoryService directoryService;

    public DoctorDirectoryController(DoctorDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/departments")
    public List<DepartmentResponse> listActiveDepartments() {
        return directoryService.listDepartments(false);
    }

    @GetMapping("/doctors")
    public List<PublicDoctorSummaryResponse> searchDoctors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID departmentId) {
        return directoryService.searchPublicDoctors(q, departmentId);
    }

    @GetMapping("/doctors/{id}")
    public PublicDoctorProfileResponse getPublicDoctorProfile(@PathVariable UUID id) {
        return directoryService.getPublicDoctorProfile(id);
    }

    @GetMapping("/doctors/{id}/status")
    public DoctorStatusResponse getDoctorStatus(@PathVariable UUID id) {
        return directoryService.getDoctorStatus(id);
    }

    @GetMapping("/doctors/{id}/schedules")
    public DoctorSchedulesResponse getDoctorSchedules(@PathVariable UUID id) {
        return directoryService.getPublicDoctorSchedules(id);
    }
}
