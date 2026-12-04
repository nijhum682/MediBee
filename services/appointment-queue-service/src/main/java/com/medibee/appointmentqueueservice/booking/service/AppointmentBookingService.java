package com.medibee.appointmentqueueservice.booking.service;

import com.medibee.appointmentqueueservice.availability.model.DoctorAvailabilityResponse;
import com.medibee.appointmentqueueservice.availability.model.SlotStatus;
import com.medibee.appointmentqueueservice.availability.model.TimeSlotDto;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import com.medibee.appointmentqueueservice.availability.service.InvalidAvailabilityRequestException;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.model.AppointmentReferenceDto;
import com.medibee.appointmentqueueservice.booking.model.AppointmentSummaryDto;
import com.medibee.appointmentqueueservice.booking.model.CreateAppointmentRequest;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Clock;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Orchestrates appointment booking, own-patient history, cancellation, and clinical reference lookup.
 */
@Service
public class AppointmentBookingService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final DoctorAvailabilityService availabilityService;
    private final AppointmentStore appointmentStore;
    private final Clock hospitalClock;

    public AppointmentBookingService(
            DoctorAvailabilityService availabilityService,
            AppointmentStore appointmentStore,
            Clock hospitalClock) {
        this.availabilityService = availabilityService;
        this.appointmentStore = appointmentStore;
        this.hospitalClock = hospitalClock;
    }

    public AppointmentSummaryDto createAppointment(UUID patientId, CreateAppointmentRequest request) {
        boolean dateOnly = request.startTime() == null || request.startTime().isBlank();
        DoctorAvailabilityResponse availability = availabilityService.getAvailability(request.doctorId(), request.date());

        if (!availability.active()) {
            throw new InvalidAvailabilityRequestException("Doctor is currently unavailable for appointments");
        }

        LocalTime slotStart = null;
        LocalTime slotEnd = null;
        if (dateOnly) {
            if (availability.slots().stream().noneMatch(TimeSlotDto::selectable)) {
                throw new InvalidAvailabilityRequestException("No appointments on this date");
            }
        } else {
            slotStart = parseTime(request.startTime());
            String formattedStart = slotStart.format(TIME_FORMAT);
            TimeSlotDto matchedSlot = availability.slots().stream()
                    .filter(slot -> slot.startTime().equals(formattedStart))
                    .findFirst()
                    .orElseThrow(() -> new InvalidAvailabilityRequestException(
                            "Requested slot " + formattedStart + " is not in the doctor's published schedule"));

            if (matchedSlot.status() == SlotStatus.PAST) {
                throw new InvalidAvailabilityRequestException("Cannot book a past time slot");
            }
            if (matchedSlot.status() == SlotStatus.BOOKED || !matchedSlot.selectable()) {
                throw new SlotConflictException("Selected time slot is already booked");
            }

            slotEnd = LocalTime.parse(matchedSlot.endTime(), TIME_FORMAT);
        }
        UUID appointmentId = UUID.randomUUID();
        String bookingReference = buildBookingReference(request.date().format(DateTimeFormatter.BASIC_ISO_DATE), appointmentId);

        var candidate = new AppointmentRecord(
                appointmentId,
                bookingReference,
                availability.doctorId(),
                availability.doctorName(),
                availability.department(),
                patientId,
                availability.date(),
                slotStart,
                slotEnd,
                availability.timeZone(),
                AppointmentStatus.BOOKED,
                normalizeOptionalText(request.reason()),
                null,
                hospitalClock.instant(),
                null);

        return toSummary(appointmentStore.createBooking(candidate));
    }

    public List<AppointmentSummaryDto> getMyAppointments(UUID patientId) {
        return appointmentStore.findByPatientId(patientId).stream()
                .map(this::toSummary)
                .toList();
    }

    public AppointmentSummaryDto getMyAppointment(UUID patientId, UUID appointmentId) {
        AppointmentRecord record = loadOwnedAppointment(patientId, appointmentId);
        return toSummary(record);
    }

    public AppointmentSummaryDto cancelAppointment(UUID patientId, UUID appointmentId, String cancellationReason) {
        AppointmentRecord existing = loadOwnedAppointment(patientId, appointmentId);
        if (existing.status() != AppointmentStatus.BOOKED
                    && existing.status() != AppointmentStatus.ACCEPTED) {
            throw new SlotConflictException("Only BOOKED appointments can be cancelled (current status: " + existing.status() + ")");
        }
        AppointmentRecord updated = appointmentStore.saveCancellation(
                appointmentId,
                normalizeOptionalText(cancellationReason),
                hospitalClock.instant());
        return toSummary(updated);
    }

    public AppointmentReferenceDto getAppointmentReference(UUID appointmentId) {
        AppointmentRecord record = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        return new AppointmentReferenceDto(
                record.id(),
                record.bookingReference(),
                record.doctorId(),
                record.patientId(),
                record.appointmentDate(),
                record.slotStart() == null ? null : record.slotStart().format(TIME_FORMAT),
                record.slotEnd() == null ? null : record.slotEnd().format(TIME_FORMAT),
                record.timeZone(),
                record.status());
    }

    private AppointmentRecord loadOwnedAppointment(UUID patientId, UUID appointmentId) {
        AppointmentRecord record = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        if (!record.patientId().equals(patientId)) {
            throw new ForbiddenBookingException("You are not authorized to access this appointment");
        }
        return record;
    }

    private LocalTime parseTime(String rawTime) {
        try {
            return LocalTime.parse(rawTime.trim(), TIME_FORMAT);
        } catch (DateTimeParseException ex) {
            throw new InvalidAvailabilityRequestException("startTime must be in HH:mm format");
        }
    }

    private String normalizeOptionalText(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String buildBookingReference(String compactDate, UUID appointmentId) {
        return "MB-" + compactDate + "-" + appointmentId.toString().substring(0, 6).toUpperCase();
    }

    private AppointmentSummaryDto toSummary(AppointmentRecord record) {
        return new AppointmentSummaryDto(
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
                record.cancellationReason(),
                record.createdAt());
    }
}
