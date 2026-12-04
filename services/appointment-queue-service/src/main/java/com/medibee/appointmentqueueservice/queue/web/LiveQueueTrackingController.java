package com.medibee.appointmentqueueservice.queue.web;

import com.medibee.appointmentqueueservice.booking.web.PatientIdentityExtractor;
import com.medibee.appointmentqueueservice.queue.model.LiveQueueStatusDto;
import com.medibee.appointmentqueueservice.queue.service.LiveQueueTrackingService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only REST endpoint exposing patient-authorized live queue progress.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class LiveQueueTrackingController {

    private final LiveQueueTrackingService trackingService;
    private final PatientIdentityExtractor identityExtractor;

    public LiveQueueTrackingController(
            LiveQueueTrackingService trackingService,
            PatientIdentityExtractor identityExtractor) {
        this.trackingService = trackingService;
        this.identityExtractor = identityExtractor;
    }

    @GetMapping("/{appointmentId}/live-queue")
    public LiveQueueStatusDto getLiveQueueStatus(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        UUID patientId = identityExtractor.requirePatientId(authorization, rawPatientId, rawRole);
        return trackingService.getLiveQueueStatus(patientId, appointmentId);
    }
}
