package com.medibee.webapp.auth;

import com.medibee.webapp.admin.AdminStaffClient;
import com.medibee.webapp.appointments.CheckInGatewayClient;
import com.medibee.webapp.appointments.AvailabilityGatewayClient;
import com.medibee.webapp.appointments.QueueGatewayClient;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DashboardController {

    private final IdentityAuthClient identityAuthClient;
    private final AdminStaffClient adminStaffClient;
    private final StaffWorkspaceGatewayClient workspaceClient;
    private final CheckInGatewayClient checkInGatewayClient;
    private final QueueGatewayClient queueGatewayClient;
    private final ZoneId hospitalZone;
    private final AssistantWorkflowController assistantWorkflow;
    private final AvailabilityGatewayClient availabilityClient;

    public DashboardController(
            IdentityAuthClient identityAuthClient,
            AdminStaffClient adminStaffClient,
            StaffWorkspaceGatewayClient workspaceClient,
            CheckInGatewayClient checkInGatewayClient,
            QueueGatewayClient queueGatewayClient,
            AssistantWorkflowController assistantWorkflow,
            AvailabilityGatewayClient availabilityClient,
            @Value("${medibee.appointments.zone-id:Asia/Dhaka}") String zoneId) {
        this.identityAuthClient = identityAuthClient;
        this.adminStaffClient = adminStaffClient;
        this.workspaceClient = workspaceClient;
        this.checkInGatewayClient = checkInGatewayClient;
        this.queueGatewayClient = queueGatewayClient;
        this.assistantWorkflow = assistantWorkflow;
        this.availabilityClient = availabilityClient;
        this.hospitalZone = ZoneId.of(zoneId);
    }

    @GetMapping("/doctor/dashboard")
    public String doctorDashboard(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String date,
            Model model) {
        LocalDate targetDate = parseDate(date);
        boolean isToday = targetDate.equals(LocalDate.now(hospitalZone));
        String token = user != null ? user.accessToken() : null;
        var assignmentFuture = CompletableFuture.supplyAsync(() -> workspaceClient.fetchMyAssignment(token));
        var upcomingFuture = CompletableFuture.supplyAsync(() -> workspaceClient.fetchDoctorUpcomingAppointments(user, targetDate));
        var previousHistoryFuture = CompletableFuture.supplyAsync(() -> workspaceClient.fetchDoctorCompletedVisits(user));
        var assignment = assignmentFuture.join();
        var upcoming = upcomingFuture.join();
        var previousHistory = previousHistoryFuture.join();
        Map<java.util.UUID, String> patientNames = new ConcurrentHashMap<>();
        var nameFutures = java.util.stream.Stream.concat(
                upcoming.stream().map(StaffWorkspaceGatewayClient.DoctorUpcomingAppointmentView::patientId),
                previousHistory.stream().map(StaffWorkspaceGatewayClient.DoctorVisitHistoryView::patientIdentityId))
                .filter(java.util.Objects::nonNull)
                .distinct()
                .map(patientId -> CompletableFuture.runAsync(() -> {
                    String name = workspaceClient.fetchPatientName(user, patientId);
                    if (name != null) {
                        patientNames.put(patientId, name);
                    }
                }))
                .toList();
        CompletableFuture.allOf(nameFutures.toArray(CompletableFuture[]::new)).join();
        model.addAttribute("assignment", assignment.orElse(null));
        model.addAttribute("selectedDate", targetDate.toString());
        model.addAttribute("isToday", isToday);
        model.addAttribute("upcomingAppointments", upcoming);
        model.addAttribute("patientNames", patientNames);
        model.addAttribute("previousHistory", previousHistory);
        return "doctor/dashboard";
    }

    @PostMapping("/doctor/assistant/choose")
    public String chooseAssistant(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam java.util.UUID assistantId,
            RedirectAttributes redirectAttributes) {
        String token = user != null ? user.accessToken() : null;
        try {
            var chosen = workspaceClient.chooseAssistant(token, assistantId);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Assigned " + (chosen != null ? chosen.assistantName() : "assistant") + " to your workspace.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", "Could not assign selected pending assistant.");
        }
        return "redirect:/doctor/profile";
    }

    @GetMapping("/assistant/dashboard")
    public String assistantDashboard(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) java.util.UUID symptomAppointment,
            Model model) {
        LocalDate targetDate = parseDate(date);
        String token = user != null ? user.accessToken() : null;
        var summaryFuture = CompletableFuture.supplyAsync(() -> user != null
                ? identityAuthClient.fetchProtectedSummary("/api/v1/identity/staff/me/summary", token)
                : Map.<String, Object>of());
        var assignmentFuture = CompletableFuture.supplyAsync(() -> workspaceClient.fetchMyAssignment(token));
        Map<String, Object> summary = summaryFuture.join();
        Optional<StaffWorkspaceGatewayClient.MyAssignmentView> assignment = assignmentFuture.join();

        CheckInGatewayClient.SearchResult appointmentRequests = new CheckInGatewayClient.SearchResult(List.of(), null);
        QueueGatewayClient.BoardResult queueResult = new QueueGatewayClient.BoardResult(null, null);
        if (user != null && user.id() != null && assignment.isPresent()) {
            var reqFuture = CompletableFuture.supplyAsync(() -> checkInGatewayClient.searchAppointments(user.id(), "ASSISTANT", targetDate, null));
            var boardFuture = CompletableFuture.supplyAsync(() -> queueGatewayClient.fetchCurrentBoard(user.id(), "ASSISTANT", targetDate));
            appointmentRequests = reqFuture.join();
            queueResult = boardFuture.join();
        }

        model.addAttribute("dashboardHeading", "Medical Assistant Workspace");
        model.addAttribute("dashboardSubtitle", "Assist your assigned doctor with appointment requests, check-ins, and queue flow.");
        model.addAttribute("serviceSummary", summary);
        model.addAttribute("selectedDate", targetDate.toString());
        model.addAttribute("assignment", assignment.orElse(null));
        model.addAttribute("appointmentRequests", appointmentRequests.appointments());
        model.addAttribute("requestsError", appointmentRequests.errorMessage());
        var symptomPatients = appointmentRequests.appointments().stream()
                .filter(appointment -> List.of("ACCEPTED", "CHECKED_IN", "IN_QUEUE", "COMPLETED").contains(appointment.status()))
                .toList();
        var selectedVisit = symptomAppointment == null
                ? symptomPatients.stream().findFirst().orElse(null)
                : symptomPatients.stream()
                        .filter(appointment -> appointment.appointmentId().equals(symptomAppointment))
                        .findFirst().orElse(null);
        Map<java.util.UUID, String> assistantPatientNames = new java.util.HashMap<>();
        for (var visit : appointmentRequests.appointments()) {
            if (!List.of("BOOKED", "ACCEPTED", "CHECKED_IN", "IN_QUEUE", "COMPLETED").contains(visit.status())) {
                continue;
            }
            if (!assistantPatientNames.containsKey(visit.patientId())) {
                assistantPatientNames.put(visit.patientId(), assistantWorkflow.loadPatientName(visit.appointmentId()));
            }
        }
        Map<java.util.UUID, Integer> assistantSerials = new java.util.HashMap<>();
        if (queueResult.board() != null && queueResult.board().entries() != null) {
            for (var entry : queueResult.board().entries()) {
                assistantSerials.put(entry.appointmentId(), entry.serialNumber());
            }
        }
        var acceptedPatients = symptomPatients.stream()
                .filter(visit -> !"COMPLETED".equals(visit.status()))
                .sorted(java.util.Comparator.comparing(
                        visit -> assistantSerials.get(visit.appointmentId()),
                        java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
        model.addAttribute("acceptedPatients", acceptedPatients);
        model.addAttribute("assistantSerials", assistantSerials);
        model.addAttribute("assistantPatientNames", assistantPatientNames);
        model.addAttribute("symptomPatients", symptomPatients);
        model.addAttribute("selectedSymptomVisit", selectedVisit);
        model.addAttribute("symptomLines", selectedVisit == null ? List.of()
                : assistantWorkflow.loadSymptoms(selectedVisit.appointmentId()).lines().filter(line -> !line.isBlank()).toList());
        var schedules = assignment.isPresent() ? assistantWorkflow.loadSchedules() : List.<AssistantWorkflowController.ScheduleView>of();
        model.addAttribute("schedules", schedules);
        model.addAttribute("weekdays", java.time.DayOfWeek.values());
        var dayWindows = schedules.stream()
                .filter(window -> window.active() && window.dayOfWeek() == targetDate.getDayOfWeek()).toList();
        model.addAttribute("dateWindows", dayWindows);
        Map<java.util.UUID, List<AssistantWorkflowController.ScheduleView>> openWindows = new java.util.HashMap<>();
        var pending = appointmentRequests.appointments().stream().filter(visit -> "BOOKED".equals(visit.status())).toList();
        if (assignment.isPresent() && !pending.isEmpty() && !dayWindows.isEmpty()) {
            var result = availabilityClient.fetchAvailability(assignment.get().doctorId(), targetDate);
            if (result != null && result.availability() != null && result.availability().slots() != null) {
                var slots = result.availability().slots();
                var now = java.time.ZonedDateTime.now(hospitalZone);
                for (var visit : pending) {
                    var windows = dayWindows.stream().filter(window -> slots.stream().anyMatch(slot -> {
                        var start = java.time.LocalTime.parse(slot.startTime());
                        var end = java.time.LocalTime.parse(slot.endTime());
                        boolean ownFutureSlot = slot.startTime().equals(visit.startTime())
                                && slot.endTime().equals(visit.endTime())
                                && targetDate.atTime(start).atZone(hospitalZone).isAfter(now);
                        return !start.isBefore(window.startTime()) && !end.isAfter(window.endTime())
                                && (slot.selectable() || ownFutureSlot);
                    })).toList();
                    openWindows.put(visit.appointmentId(), windows);
                }
            } else {
                model.addAttribute("scheduleAvailabilityError", "Slot availability is temporarily unavailable.");
                pending.forEach(visit -> openWindows.put(visit.appointmentId(), List.of()));
            }
        }
        model.addAttribute("openWindows", openWindows);
        model.addAttribute("queueBoard", queueResult.board());
        model.addAttribute("queueError", queueResult.errorMessage());
        return "assistant/dashboard";
    }

    private LocalDate parseDate(String rawDate) {
        LocalDate today = LocalDate.now(hospitalZone);
        if (rawDate == null || rawDate.isBlank()) {
            return today;
        }
        try {
            return LocalDate.parse(rawDate.trim());
        } catch (DateTimeParseException ex) {
            return today;
        }
    }

    @GetMapping("/admin/dashboard")
    public String adminDashboard(@AuthenticationPrincipal AuthenticatedUser user, Model model) {
        String token = user != null ? user.accessToken() : null;
        var summaryFuture = CompletableFuture.supplyAsync(() -> user != null
                ? identityAuthClient.fetchProtectedSummary("/api/v1/identity/admin/overview", token)
                : Map.<String, Object>of());
        var staffFuture = CompletableFuture.supplyAsync(() -> adminStaffClient.listStaff(token, "PENDING", null));
        Map<String, Object> summary = summaryFuture.join();
        AdminStaffClient.StaffListView pendingStaff = staffFuture.join();

        model.addAttribute("dashboardHeading", "Hospital Administration");
        model.addAttribute("dashboardSubtitle", "Review staff applications and manage account statuses.");
        model.addAttribute("serviceSummary", summary);
        model.addAttribute("pendingStaff", pendingStaff);
        return "admin/dashboard";
    }

    @RequestMapping("/access-denied")
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        return "auth/access-denied";
    }
}
