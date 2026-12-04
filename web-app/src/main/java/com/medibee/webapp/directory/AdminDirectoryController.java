package com.medibee.webapp.directory;

import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.directory.DoctorDirectoryClient.DirectoryClientException;
import com.medibee.webapp.directory.DoctorDirectoryClient.DoctorSelfProfileView;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminDirectoryController {

    private final DoctorDirectoryClient directoryClient;

    public AdminDirectoryController(DoctorDirectoryClient directoryClient) {
        this.directoryClient = directoryClient;
    }

    @GetMapping("/departments")
    public String departmentsPage(@AuthenticationPrincipal AuthenticatedUser admin, Model model) {
        populateDepartmentsModel(admin, model, new DepartmentForm());
        return "admin/departments";
    }

    @PostMapping("/departments")
    public String createDepartment(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @Valid @ModelAttribute("departmentForm") DepartmentForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateDepartmentsModel(admin, model, form);
            return "admin/departments";
        }
        try {
            directoryClient.createDepartment(admin.accessToken(), form);
            redirectAttributes.addFlashAttribute("successMessage", "Department created.");
            return "redirect:/admin/departments";
        } catch (DirectoryClientException ex) {
            populateDepartmentsModel(admin, model, form);
            model.addAttribute("errorMessage", ex.getMessage());
            return "admin/departments";
        }
    }

    @PostMapping("/departments/{id}")
    public String updateDepartment(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID id,
            @ModelAttribute DepartmentForm form,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.updateDepartment(admin.accessToken(), id, form);
            redirectAttributes.addFlashAttribute("successMessage", "Department updated.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    @PostMapping("/directory/policy")
    public String updatePolicy(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @RequestParam String bmdcVisibility,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.updateDirectoryPolicy(admin.accessToken(), bmdcVisibility);
            redirectAttributes.addFlashAttribute("successMessage", "Hospital BMDC visibility policy updated.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/departments";
    }

    @GetMapping("/directory/doctors")
    public String adminDoctorsPage(@AuthenticationPrincipal AuthenticatedUser admin, Model model) {
        model.addAttribute("doctors", directoryClient.listAdminDoctors(admin.accessToken()));
        model.addAttribute("policy", directoryClient.getDirectoryPolicy(admin.accessToken()));
        return "admin/doctors";
    }

    @GetMapping("/doctors/{doctorId}")
    public String adminDoctorDetail(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID doctorId,
            Model model) {
        DoctorSelfProfileView profile = directoryClient.getAdminDoctorProfile(admin.accessToken(), doctorId);
        model.addAttribute("profile", profile);
        model.addAttribute("profileForm", DoctorManagementController.toForm(profile));
        model.addAttribute("scheduleForm", new ScheduleSlotForm());
        model.addAttribute("departments", directoryClient.listAllDepartments(admin.accessToken()));
        model.addAttribute("daysOfWeek", DayOfWeek.values());
        return "admin/doctor-directory-detail";
    }

    @PostMapping("/doctors/{doctorId}/profile")
    public String updateAdminDoctorProfile(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID doctorId,
            @Valid @ModelAttribute("profileForm") DoctorProfileForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            DoctorSelfProfileView profile = directoryClient.getAdminDoctorProfile(admin.accessToken(), doctorId);
            model.addAttribute("profile", profile);
            model.addAttribute("scheduleForm", new ScheduleSlotForm());
            model.addAttribute("departments", directoryClient.listAllDepartments(admin.accessToken()));
            model.addAttribute("daysOfWeek", DayOfWeek.values());
            return "admin/doctor-directory-detail";
        }
        try {
            directoryClient.updateAdminDoctorProfile(admin.accessToken(), doctorId, form);
            redirectAttributes.addFlashAttribute("successMessage", "Doctor directory profile updated.");
            return "redirect:/admin/doctors/" + doctorId;
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/doctors/" + doctorId;
        }
    }

    @PostMapping("/doctors/{doctorId}/schedules")
    public String addAdminDoctorSchedule(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID doctorId,
            @Valid @ModelAttribute("scheduleForm") ScheduleSlotForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            DoctorSelfProfileView profile = directoryClient.getAdminDoctorProfile(admin.accessToken(), doctorId);
            model.addAttribute("profile", profile);
            model.addAttribute("profileForm", DoctorManagementController.toForm(profile));
            model.addAttribute("departments", directoryClient.listAllDepartments(admin.accessToken()));
            model.addAttribute("daysOfWeek", DayOfWeek.values());
            return "admin/doctor-directory-detail";
        }
        try {
            directoryClient.addAdminDoctorSchedule(admin.accessToken(), doctorId, form);
            redirectAttributes.addFlashAttribute("successMessage", "Doctor schedule slot added.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/doctors/" + doctorId;
    }

    @PostMapping("/doctors/{doctorId}/schedules/{slotId}/toggle")
    public String toggleAdminDoctorSchedule(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.toggleAdminDoctorSchedule(admin.accessToken(), doctorId, slotId);
            redirectAttributes.addFlashAttribute("successMessage", "Schedule slot updated.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/doctors/" + doctorId;
    }

    @PostMapping("/doctors/{doctorId}/schedules/{slotId}/delete")
    public String deleteAdminDoctorSchedule(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID doctorId,
            @PathVariable UUID slotId,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.deleteAdminDoctorSchedule(admin.accessToken(), doctorId, slotId);
            redirectAttributes.addFlashAttribute("successMessage", "Schedule slot deleted.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/doctors/" + doctorId;
    }

    private void populateDepartmentsModel(AuthenticatedUser admin, Model model, DepartmentForm form) {
        model.addAttribute("departments", directoryClient.listAllDepartments(admin.accessToken()));
        model.addAttribute("policy", directoryClient.getDirectoryPolicy(admin.accessToken()));
        model.addAttribute("departmentForm", form);
    }
}
