package com.medibee.appointmentqueueservice.booking.web;

import com.medibee.appointmentqueueservice.booking.model.AppointmentReferenceDto;
import com.medibee.appointmentqueueservice.booking.model.AppointmentSummaryDto;
import com.medibee.appointmentqueueservice.booking.model.CancelAppointmentRequest;
import com.medibee.appointmentqueueservice.booking.model.CreateAppointmentRequest;
import com.medibee.appointmentqueueservice.booking.service.AppointmentBookingService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for appointment creation, cancellation, patient history, and clinical reference lookup.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentBookingController {

    private final AppointmentBookingService bookingService;
    private final PatientIdentityExtractor identityExtractor;

    public AppointmentBookingController(
            AppointmentBookingService bookingService,
            PatientIdentityExtractor identityExtractor) {
        this.bookingService = bookingService;
        this.identityExtractor = identityExtractor;
    }

    @PostMapping
    public ResponseEntity<AppointmentSummaryDto> createAppointment(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @Valid @RequestBody CreateAppointmentRequest request) {
        UUID patientId = identityExtractor.requirePatientId(authorization, rawPatientId, rawRole);
        AppointmentSummaryDto created = bookingService.createAppointment(patientId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/my")
    public List<AppointmentSummaryDto> getMyAppointments(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        UUID patientId = identityExtractor.requirePatientId(authorization, rawPatientId, rawRole);
        return bookingService.getMyAppointments(patientId);
    }

    @GetMapping("/{appointmentId}")
    public AppointmentSummaryDto getMyAppointment(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        UUID patientId = identityExtractor.requirePatientId(authorization, rawPatientId, rawRole);
        return bookingService.getMyAppointment(patientId, appointmentId);
    }

    @PostMapping("/{appointmentId}/cancel")
    public AppointmentSummaryDto cancelAppointment(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @Valid @RequestBody(required = false) CancelAppointmentRequest request) {
        UUID patientId = identityExtractor.requirePatientId(authorization, rawPatientId, rawRole);
        String reason = request != null ? request.reason() : null;
        return bookingService.cancelAppointment(patientId, appointmentId, reason);
    }

    @GetMapping("/{appointmentId}/reference")
    public AppointmentReferenceDto getAppointmentReference(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Patient-Id", required = false) String rawPatientId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        AppointmentReferenceDto reference = bookingService.getAppointmentReference(appointmentId);
        identityExtractor.authorizeReferenceAccess(reference.patientId(), authorization, rawPatientId, rawRole);
        return reference;
    }
}
