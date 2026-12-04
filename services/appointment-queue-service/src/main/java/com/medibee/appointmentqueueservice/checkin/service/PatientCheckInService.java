package com.medibee.appointmentqueueservice.checkin.service;

import com.medibee.appointmentqueueservice.availability.service.InvalidAvailabilityRequestException;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.AppointmentNotFoundException;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import com.medibee.appointmentqueueservice.checkin.port.DoctorAssignmentClient;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Enforces assignment authorization and ACCEPTED -> CHECKED_IN status transitions.
 */
@Service
public class PatientCheckInService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppointmentStore appointmentStore;
    private final DoctorAssignmentClient assignmentClient;
    private final AppointmentProperties properties;
    private final Clock hospitalClock;

    public PatientCheckInService(
            AppointmentStore appointmentStore,
            DoctorAssignmentClient assignmentClient,
            AppointmentProperties properties,
            Clock hospitalClock) {
        this.appointmentStore = appointmentStore;
        this.assignmentClient = assignmentClient;
        this.properties = properties;
        this.hospitalClock = hospitalClock;
    }

    public List<CheckInAppointmentDto> searchAppointments(
            CallerPrincipal staff,
            LocalDate requestedDate,
            UUID requestedDoctorId,
            String query) {

        LocalDate targetDate = requestedDate != null
                ? requestedDate
                : LocalDate.now(hospitalClock.withZone(ZoneId.of(properties.getZoneId())));

        UUID scopedDoctorId = requestedDoctorId;
        if (staff.role() == UserRole.ASSISTANT) {
            UUID assignedDoctorId = assignmentClient.findAssignedDoctorId(staff.userId())
                    .orElseThrow(() -> new ForbiddenBookingException(
                            "Assistant is not assigned to an active doctor"));
            if (requestedDoctorId != null && !requestedDoctorId.equals(assignedDoctorId)) {
                throw new ForbiddenBookingException(
                        "Assigned assistant cannot search appointments for another doctor");
            }
            scopedDoctorId = assignedDoctorId;
        }

        return appointmentStore.findForCheckIn(targetDate, scopedDoctorId, query).stream()
                .map(this::toDto)
                .toList();
    }

    public CheckInAppointmentDto checkIn(CallerPrincipal staff, UUID appointmentId) {
        AppointmentRecord existing = verifyAppointment(staff, appointmentId);
        LocalDate today = LocalDate.now(hospitalClock.withZone(ZoneId.of(properties.getZoneId())));
        if (existing.appointmentDate().isBefore(today)) {
            throw new InvalidAvailabilityRequestException(
                    "Cannot check in an appointment from a past date: " + existing.appointmentDate());
        }

        if (existing.status() == AppointmentStatus.CHECKED_IN) {
            throw new SlotConflictException("Appointment is already checked in");
        }
        if (existing.status() != AppointmentStatus.ACCEPTED) {
            throw new SlotConflictException(
                    "Invalid check-in transition from status " + existing.status());
        }

        AppointmentRecord updated = appointmentStore.saveCheckIn(
                appointmentId, staff.userId(), hospitalClock.instant());
        return toDto(updated);
    }

    public CheckInAppointmentDto accept(CallerPrincipal staff, UUID appointmentId) {
        AppointmentRecord existing = verifyAppointment(staff, appointmentId);
        if (existing.status() == AppointmentStatus.ACCEPTED) return toDto(existing);
        if (existing.slotStart() == null) {
            throw new SlotConflictException("Choose a schedule window to approve this request");
        }
        return toDto(appointmentStore.transitionQueueStatus(appointmentId,
                AppointmentStatus.BOOKED, AppointmentStatus.ACCEPTED, hospitalClock.instant()));
    }

    public CheckInAppointmentDto reject(CallerPrincipal staff, UUID appointmentId) {
        AppointmentRecord existing = verifyAppointment(staff, appointmentId);
        if (existing.status() == AppointmentStatus.REJECTED) {
            return toDto(existing);
        }
        return toDto(appointmentStore.transitionQueueStatus(appointmentId,
                AppointmentStatus.BOOKED, AppointmentStatus.REJECTED, hospitalClock.instant()));
    }

    private AppointmentRecord verifyAppointment(CallerPrincipal staff, UUID appointmentId) {
        AppointmentRecord existing = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));

        if (staff.role() == UserRole.ASSISTANT) {
            boolean assigned = assignmentClient.isAssistantAssignedToDoctor(staff.userId(), existing.doctorId());
            if (!assigned) {
                throw new ForbiddenBookingException(
                        "Only the assigned assistant or authorized staff may manage this appointment");
            }
        }

        return existing;
    }

    private CheckInAppointmentDto toDto(AppointmentRecord record) {
        return new CheckInAppointmentDto(
                record.id(),
                record.bookingReference(),
                record.doctorId(),
                record.doctorName(),
                record.department(),
                record.patientId(),
                record.appointmentDate(),
                record.slotStart() == null ? null : record.slotStart().format(TIME_FORMAT),
                record.slotEnd() == null ? null : record.slotEnd().format(TIME_FORMAT),
                record.timeZone(),
                record.status(),
                record.reason(),
                record.checkedInAt(),
                record.checkedInBy());
    }
}
