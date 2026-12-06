package com.medibee.webapp.directory;

import com.medibee.webapp.auth.AuthenticatedUser;
import com.medibee.webapp.auth.StaffWorkspaceGatewayClient;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/doctor")
public class DoctorManagementController {

    private final DoctorDirectoryClient directoryClient;
    private final StaffWorkspaceGatewayClient workspaceClient;

    public DoctorManagementController(
            DoctorDirectoryClient directoryClient,
            StaffWorkspaceGatewayClient workspaceClient) {
        this.directoryClient = directoryClient;
        this.workspaceClient = workspaceClient;
    }

    @GetMapping("/profile")
    public String profilePage(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        DoctorSelfProfileView profile = directoryClient.getMyProfile(user.accessToken());
        DoctorProfileForm form = toForm(profile);
        model.addAttribute("profile", profile);
        model.addAttribute("profileForm", form);
        model.addAttribute("departments", directoryClient.listActiveDepartments());
        model.addAttribute("assignment", workspaceClient.fetchMyAssignment(user.accessToken()).orElse(null));
        model.addAttribute("pendingAssistants", workspaceClient.fetchPendingUnassignedAssistants(user.accessToken()));
        return "doctor/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @ModelAttribute("profileForm") DoctorProfileForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("profile", directoryClient.getMyProfile(user.accessToken()));
            model.addAttribute("departments", directoryClient.listActiveDepartments());
            return "doctor/profile";
        }
        try {
            directoryClient.updateMyProfile(user.accessToken(), form);
            redirectAttributes.addFlashAttribute("successMessage", "Professional profile updated.");
            return "redirect:/doctor/profile";
        } catch (DirectoryClientException ex) {
            model.addAttribute("profile", directoryClient.getMyProfile(user.accessToken()));
            model.addAttribute("departments", directoryClient.listActiveDepartments());
            model.addAttribute("errorMessage", ex.getMessage());
            return "doctor/profile";
        }
    }

    @GetMapping("/schedules")
    public String schedulesPage(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        DoctorSelfProfileView profile = directoryClient.getMyProfile(user.accessToken());
        model.addAttribute("profile", profile);
        model.addAttribute("scheduleForm", new ScheduleSlotForm());
        model.addAttribute("daysOfWeek", DayOfWeek.values());
        return "doctor/schedules";
    }

    @PostMapping("/schedules")
    public String addSchedule(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @ModelAttribute("scheduleForm") ScheduleSlotForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("profile", directoryClient.getMyProfile(user.accessToken()));
            model.addAttribute("daysOfWeek", DayOfWeek.values());
            return "doctor/schedules";
        }
        try {
            directoryClient.addMySchedule(user.accessToken(), form);
            redirectAttributes.addFlashAttribute("successMessage", "Consultation schedule slot added.");
            return "redirect:/doctor/schedules";
        } catch (DirectoryClientException ex) {
            model.addAttribute("profile", directoryClient.getMyProfile(user.accessToken()));
            model.addAttribute("daysOfWeek", DayOfWeek.values());
            model.addAttribute("errorMessage", ex.getMessage());
            return "doctor/schedules";
        }
    }

    @PostMapping("/schedules/{slotId}/toggle")
    public String toggleSchedule(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID slotId,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.toggleMySchedule(user.accessToken(), slotId);
            redirectAttributes.addFlashAttribute("successMessage", "Schedule slot availability updated.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/doctor/schedules";
    }

    @PostMapping("/schedules/{slotId}/delete")
    public String deleteSchedule(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID slotId,
            RedirectAttributes redirectAttributes) {
        try {
            directoryClient.deleteMySchedule(user.accessToken(), slotId);
            redirectAttributes.addFlashAttribute("successMessage", "Schedule slot removed.");
        } catch (DirectoryClientException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/doctor/schedules";
    }

    static DoctorProfileForm toForm(DoctorSelfProfileView profile) {
        DoctorProfileForm form = new DoctorProfileForm();
        if (profile != null) {
            form.setDepartmentId(profile.departmentId());
            form.setSpecialization(profile.specialization());
            form.setTitle(profile.title());
            form.setQualifications(profile.qualifications());
            form.setBio(profile.bio());
            form.setExperienceYears(profile.experienceYears());
            form.setConsultationRoom(profile.consultationRoom());
            form.setConsultationFee(profile.consultationFee());
            form.setPublished(profile.published());
        }
        return form;
    }
}
