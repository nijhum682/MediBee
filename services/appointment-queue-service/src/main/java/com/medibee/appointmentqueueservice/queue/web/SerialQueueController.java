package com.medibee.appointmentqueueservice.queue.web;

import com.medibee.appointmentqueueservice.queue.model.CreateQueueSessionRequest;
import com.medibee.appointmentqueueservice.queue.model.DoctorUpcomingAppointmentDto;
import com.medibee.appointmentqueueservice.queue.model.QueueActionRequest;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.service.SerialQueueService;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for creating queue sessions, issuing serials, calling next, skipping, and completing.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class SerialQueueController {

    private final SerialQueueService queueService;
    private final QueueStaffExtractor staffExtractor;

    public SerialQueueController(SerialQueueService queueService, QueueStaffExtractor staffExtractor) {
        this.queueService = queueService;
        this.staffExtractor = staffExtractor;
    }

    @PostMapping("/queues/sessions")
    public QueueBoardResponse createOrOpenSession(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @RequestBody(required = false) CreateQueueSessionRequest request) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        UUID doctorId = request != null ? request.doctorId() : null;
        LocalDate date = request != null ? request.date() : null;
        return queueService.createOrOpenSession(actor, doctorId, date);
    }

    @GetMapping("/queues/current")
    public QueueBoardResponse getCurrentQueueBoard(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        return queueService.getCurrentQueueBoard(actor, doctorId, date);
    }

    @GetMapping("/doctor/upcoming")
    public List<DoctorUpcomingAppointmentDto> getDoctorUpcoming(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        return queueService.getDoctorUpcomingAppointments(actor, doctorId, date);
    }

    @PostMapping("/{appointmentId}/queue")
    public ResponseEntity<QueueEntryDto> issueSerial(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        QueueEntryDto issued = queueService.issueSerial(actor, appointmentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(issued);
    }

    @PostMapping("/queues/sessions/{sessionId}/call-next")
    public QueueEntryDto callNext(
            @PathVariable UUID sessionId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        return queueService.callNext(actor, sessionId);
    }

    @PostMapping("/queues/entries/{entryId}/skip")
    public QueueEntryDto skipEntry(
            @PathVariable UUID entryId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @Valid @RequestBody(required = false) QueueActionRequest request) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        String reason = request != null ? request.reason() : null;
        return queueService.skipEntry(actor, entryId, reason);
    }

    @PostMapping("/queues/entries/{entryId}/complete")
    public QueueEntryDto completeEntry(
            @PathVariable UUID entryId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @Valid @RequestBody(required = false) QueueActionRequest request) {
        CallerPrincipal actor = staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole);
        String reason = request != null ? request.reason() : null;
        return queueService.completeEntry(actor, entryId, reason);
    }
    @PostMapping("/{appointmentId}/complete-visit")
    public QueueEntryDto completeVisit(@PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        return queueService.completeVisit(
                staffExtractor.requireQueueOperator(authorization, rawStaffId, rawRole), appointmentId);
    }
    @PostMapping("/{appointmentId}/approve-window")
    public QueueEntryDto approveWindow(@PathVariable UUID appointmentId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) java.time.LocalTime windowStart,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String staffId,
            @RequestHeader(value = "X-User-Role", required = false) String role) {
        return queueService.approveDateRequest(staffExtractor.requireQueueOperator(authorization, staffId, role),
                appointmentId, windowStart);
    }
}
