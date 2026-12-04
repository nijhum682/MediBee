package com.medibee.webapp.appointments;

import com.medibee.webapp.appointments.LiveQueueGatewayClient.LiveQueueResult;
import com.medibee.webapp.auth.AuthenticatedUser;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Thymeleaf and JSON polling controller for patient live queue progress.
 */
@Controller
public class LiveQueuePageController {

    private final LiveQueueGatewayClient liveQueueClient;
    private final PatientSessionHelper sessionHelper;

    public LiveQueuePageController(
            LiveQueueGatewayClient liveQueueClient,
            PatientSessionHelper sessionHelper) {
        this.liveQueueClient = liveQueueClient;
        this.sessionHelper = sessionHelper;
    }

    @GetMapping("/appointments/{appointmentId}/track")
    public String trackQueue(
            @PathVariable UUID appointmentId,
            Authentication authentication,
            HttpSession session,
            HttpServletResponse response,
            Model model) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("authRequired", true);
            return "appointments/live-queue";
        }

        model.addAttribute("authRequired", false);
        model.addAttribute("demoSession", sessionHelper.isLocalDemoAuthActive(authentication, session));

        LiveQueueResult result = authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user
                ? liveQueueClient.fetchLiveQueue(patientId.get(), appointmentId, user.accessToken())
                : liveQueueClient.fetchLiveQueue(patientId.get(), appointmentId);
        if (result.errorMessage() != null || result.status() == null) {
            model.addAttribute("errorMessage", result.errorMessage());
        } else {
            model.addAttribute("queue", result.status());
        }
        return "appointments/live-queue";
    }

    @GetMapping("/appointments/{appointmentId}/track/status")
    @ResponseBody
    public ResponseEntity<?> pollQueueStatus(
            @PathVariable UUID appointmentId,
            Authentication authentication,
            HttpSession session) {

        Optional<UUID> patientId = sessionHelper.resolvePatientId(authentication, session);
        if (patientId.isEmpty()) {
            return ResponseEntity.status(401).body(Map.of("message", "Patient sign in required"));
        }

        LiveQueueResult result = authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user
                ? liveQueueClient.fetchLiveQueue(patientId.get(), appointmentId, user.accessToken())
                : liveQueueClient.fetchLiveQueue(patientId.get(), appointmentId);
        if (result.errorMessage() != null || result.status() == null) {
            return ResponseEntity.status(result.httpStatus())
                    .body(Map.of("message", result.errorMessage()));
        }
        return ResponseEntity.ok(result.status());
    }
}
