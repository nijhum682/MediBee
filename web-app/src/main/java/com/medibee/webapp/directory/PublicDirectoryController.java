package com.medibee.webapp.directory;

import com.medibee.webapp.directory.DoctorDirectoryClient.PublicDoctorProfileView;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PublicDirectoryController {

    private final DoctorDirectoryClient directoryClient;

    public PublicDirectoryController(DoctorDirectoryClient directoryClient) {
        this.directoryClient = directoryClient;
    }

    @GetMapping("/doctors")
    public String directory(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID departmentId,
            Model model) {
        model.addAttribute("query", q != null ? q : "");
        model.addAttribute("selectedDepartmentId", departmentId);
        model.addAttribute("departments", directoryClient.listActiveDepartments());
        model.addAttribute("doctors", directoryClient.searchPublicDoctors(q, departmentId));
        return "public/doctors";
    }

    @GetMapping("/doctors/{id}")
    public String doctorProfile(@PathVariable UUID id, HttpServletResponse response, Model model) {
        Optional<PublicDoctorProfileView> doctor = directoryClient.getPublicDoctorProfile(id);
        if (doctor.isEmpty()) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            model.addAttribute("doctor", null);
            return "public/doctor-profile";
        }
        model.addAttribute("doctor", doctor.get());
        return "public/doctor-profile";
    }
}
