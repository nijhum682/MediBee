package com.medibee.appointmentqueueservice.checkin.web;

import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import com.medibee.appointmentqueueservice.checkin.service.PatientCheckInService;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for assistant/staff appointment search and patient check-in.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class PatientCheckInController {

    private final PatientCheckInService checkInService;
    private final StaffIdentityExtractor staffIdentityExtractor;

    public PatientCheckInController(
            PatientCheckInService checkInService,
            StaffIdentityExtractor staffIdentityExtractor) {
        this.checkInService = checkInService;
        this.staffIdentityExtractor = staffIdentityExtractor;
    }

    @GetMapping("/check-in/search")
    public List<CheckInAppointmentDto> searchForCheckIn(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) UUID doctorId,
            @RequestParam(required = false) String query) {
        CallerPrincipal staff = staffIdentityExtractor.requireCheckInStaff(authorization, rawStaffId, rawRole);
        return checkInService.searchAppointments(staff, date, doctorId, query);
    }

    @PostMapping("/{appointmentId}/check-in")
    public CheckInAppointmentDto checkInAppointment(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        CallerPrincipal staff = staffIdentityExtractor.requireCheckInStaff(authorization, rawStaffId, rawRole);
        return checkInService.checkIn(staff, appointmentId);
    }
    @PostMapping("/{appointmentId}/accept")
    public CheckInAppointmentDto acceptAppointment(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        CallerPrincipal staff = staffIdentityExtractor.requireCheckInStaff(authorization, rawStaffId, rawRole);
        return checkInService.accept(staff, appointmentId);
    }

    @PostMapping("/{appointmentId}/reject")
    public CheckInAppointmentDto rejectAppointment(
            @PathVariable UUID appointmentId,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Staff-Id", required = false) String rawStaffId,
            @RequestHeader(value = "X-User-Role", required = false) String rawRole) {
        CallerPrincipal staff = staffIdentityExtractor.requireCheckInStaff(authorization, rawStaffId, rawRole);
        return checkInService.reject(staff, appointmentId);
    }
}
