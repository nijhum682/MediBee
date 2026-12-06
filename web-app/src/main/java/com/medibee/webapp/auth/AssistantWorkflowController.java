package com.medibee.webapp.auth;

import com.medibee.webapp.common.CacheConfig;
import com.medibee.webapp.common.GatewayRestClientFactory;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/assistant")
public class AssistantWorkflowController {
    private static final String SCHEDULES = "/api/v1/identity/staff/me/assigned-schedules";
    private final RestClient gateway;

    public AssistantWorkflowController(GatewayRestClientFactory factory) {
        gateway = factory.createAuthenticatedClient();
    }

    public record ScheduleView(UUID id, DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime, boolean active) {}

    public List<ScheduleView> loadSchedules() {
        try {
            var schedules = gateway.get().uri(SCHEDULES).retrieve().body(ScheduleView[].class);
            return schedules == null ? List.of() : List.of(schedules);
        } catch (RestClientException ex) {
            return List.of();
        }
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    @PostMapping("/schedules")
    public String addSchedule(@RequestParam DayOfWeek day, @RequestParam LocalTime start,
            @RequestParam LocalTime end, @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.post().uri(SCHEDULES).body(Map.of("dayOfWeek", day.name(), "startTime", start.toString(),
                    "endTime", end.toString(), "slotDurationMinutes", 15, "maxPatients", 200))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not save this window. Check the times and overlaps.");
        }
        return dashboard(date, redirect);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    @PostMapping("/schedules/{id}/toggle")
    public String toggleSchedule(@PathVariable UUID id, @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.patch().uri(SCHEDULES + "/{id}/toggle", id).retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not change this schedule window.");
        }
        return dashboard(date, redirect);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTORS, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.PUBLIC_DOCTOR_PROFILE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.SCHEDULABLE_DOCTORS, allEntries = true)
    })
    @PostMapping("/schedules/{id}/delete")
    public String deleteSchedule(@PathVariable UUID id, @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.delete().uri(SCHEDULES + "/{id}", id).retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not delete this schedule window.");
        }
        return dashboard(date, redirect);
    }

    @PostMapping("/appointments/{id}/approve-window")
    public String approve(@PathVariable UUID id, @RequestParam LocalTime windowStart,
            @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.post().uri("/api/v1/appointments/{id}/approve-window?windowStart={start}", id, windowStart.toString())
                    .retrieve().toBodilessEntity();
            redirect.addFlashAttribute("successMessage", "Appointment accepted.");
        } catch (RestClientResponseException ex) {
            String message = switch (ex.getStatusCode().value()) {
                case 409 -> "This window has no available slot for the request, or the request was already handled. Check the latest list.";
                case 400 -> "The selected window is no longer available. Choose another window.";
                case 403 -> "You are no longer assigned to this appointment.";
                default -> "Could not approve the request. Please try again.";
            };
            redirect.addFlashAttribute("errorMessage", message);
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not approve this request for the selected window.");
        }
        return dashboard(date, redirect);
    }

    @PostMapping("/queue/{id}/next")
    public String next(@PathVariable UUID id, @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.post().uri("/api/v1/appointments/queues/sessions/{id}/call-next", id)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not call the next serial. Finish the current visit first.");
        }
        return dashboard(date, redirect);
    }

    @PostMapping("/symptoms/{id}")
    public String saveSymptoms(@PathVariable UUID id, @RequestParam String notes,
            @RequestParam LocalDate date, RedirectAttributes redirect) {
        try {
            gateway.put().uri("/api/v1/medical/appointments/{id}/symptoms", id)
                    .body(Map.of("notes", notes)).retrieve().toBodilessEntity();
            redirect.addFlashAttribute("successMessage", "Symptoms saved.");
        } catch (RestClientException ex) {
            redirect.addFlashAttribute("errorMessage", "Could not save symptoms for this visit.");
            redirect.addAttribute("symptomAppointment", id);
        }
        return dashboard(date, redirect);
    }

    public record PatientName(String fullName) {}

    public String loadPatientName(UUID appointmentId) {
        try {
            PatientName name = gateway.get()
                    .uri("/api/v1/medical/appointments/{id}/symptoms/patient-name", appointmentId)
                    .retrieve().body(PatientName.class);
            return name == null ? null : name.fullName();
        } catch (RestClientException ex) {
            return null;
        }
    }

    public String loadSymptoms(UUID id) {
        try {
            var response = gateway.get().uri("/api/v1/medical/appointments/{id}/symptoms", id)
                    .retrieve().body(Map.class);
            return response == null ? "" : String.valueOf(response.getOrDefault("notes", ""));
        } catch (RestClientException ex) {
            return "";
        }
    }

    private String dashboard(LocalDate date, RedirectAttributes redirect) {
        redirect.addAttribute("date", date.toString());
        return "redirect:/assistant/dashboard";
    }
}
