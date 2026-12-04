package com.medibee.appointmentqueueservice.queue.service;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.AppointmentNotFoundException;
import com.medibee.appointmentqueueservice.booking.service.ForbiddenBookingException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.queue.model.LiveQueueStatusDto;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.model.QueueSessionRecord;
import com.medibee.appointmentqueueservice.queue.port.QueueStore;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Read-only service computing patient-scoped live queue progress and clearly labeled wait estimates.
 */
@Service
public class LiveQueueTrackingService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppointmentStore appointmentStore;
    private final QueueStore queueStore;
    private final DoctorScheduleClient scheduleClient;
    private final AppointmentProperties properties;
    private final Clock hospitalClock;

    public LiveQueueTrackingService(
            AppointmentStore appointmentStore,
            QueueStore queueStore,
            DoctorScheduleClient scheduleClient,
            AppointmentProperties properties,
            Clock hospitalClock) {
        this.appointmentStore = appointmentStore;
        this.queueStore = queueStore;
        this.scheduleClient = scheduleClient;
        this.properties = properties;
        this.hospitalClock = hospitalClock;
    }

    public LiveQueueStatusDto getLiveQueueStatus(UUID patientId, UUID appointmentId) {
        AppointmentRecord appointment = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));

        if (!appointment.patientId().equals(patientId)) {
            throw new ForbiddenBookingException("You are not authorized to track another patient's appointment");
        }

        int slotMinutes = resolveSlotDurationMinutes(appointment.doctorId());
        int pollSeconds = Math.max(properties.getQueuePollSeconds(), 5);
        Optional<QueueEntryDto> entryOpt = queueStore.findEntryByAppointmentId(appointmentId);

        if (entryOpt.isPresent()) {
            return buildQueuedStatus(appointment, entryOpt.get(), slotMinutes, pollSeconds);
        }
        return buildUnqueuedStatus(appointment, slotMinutes, pollSeconds);
    }

    private LiveQueueStatusDto buildQueuedStatus(
            AppointmentRecord appointment,
            QueueEntryDto ownEntry,
            int slotMinutes,
            int pollSeconds) {

        List<QueueEntryDto> entries = queueStore.findEntriesBySession(ownEntry.sessionId());
        Integer nowServingSerial = findNowServingSerial(entries);

        Integer peopleAhead;
        Integer estimatedWait;
        String estimateLabel;
        String estimateNote;

        switch (ownEntry.status()) {
            case WAITING -> {
                int ahead = (int) entries.stream()
                        .filter(e -> e.status() == QueueEntryStatus.SERVING
                                || (e.status() == QueueEntryStatus.WAITING
                                && e.serialNumber() < ownEntry.serialNumber()))
                        .count();
                peopleAhead = ahead;
                estimatedWait = ahead * slotMinutes;
                estimateLabel = "Estimated wait (approximate)";
                estimateNote = "Estimated from " + ahead + " patient(s) ahead at ~"
                        + slotMinutes + " min per consultation. Actual consultation time may vary.";
            }
            case SERVING -> {
                peopleAhead = 0;
                estimatedWait = 0;
                estimateLabel = "Your turn now (Now Serving)";
                estimateNote = "Please proceed to the consultation room.";
            }
            case COMPLETED -> {
                peopleAhead = 0;
                estimatedWait = 0;
                estimateLabel = "Consultation completed";
                estimateNote = "This appointment's queue visit is complete.";
            }
            case SKIPPED -> {
                peopleAhead = null;
                estimatedWait = null;
                estimateLabel = "Serial skipped";
                estimateNote = "Your serial was skipped. Please contact the doctor's assistant or front desk.";
            }
            default -> {
                peopleAhead = null;
                estimatedWait = null;
                estimateLabel = "Queue status unavailable";
                estimateNote = "Please check with the front desk.";
            }
        }

        return new LiveQueueStatusDto(
                appointment.id(),
                appointment.bookingReference(),
                appointment.doctorId(),
                appointment.doctorName(),
                appointment.department(),
                appointment.appointmentDate(),
                appointment.slotStart() == null ? null : appointment.slotStart().format(TIME_FORMAT),
                appointment.slotEnd() == null ? null : appointment.slotEnd().format(TIME_FORMAT),
                appointment.timeZone(),
                appointment.status(),
                true,
                ownEntry.serialNumber(),
                ownEntry.status().name(),
                nowServingSerial,
                peopleAhead,
                estimatedWait,
                estimateLabel,
                estimateNote,
                pollSeconds,
                hospitalClock.instant());
    }

    private LiveQueueStatusDto buildUnqueuedStatus(
            AppointmentRecord appointment, int slotMinutes, int pollSeconds) {

        Optional<QueueSessionRecord> sessionOpt = queueStore.findSession(
                appointment.doctorId(), appointment.appointmentDate());

        Integer nowServingSerial = null;
        Integer activeAhead = null;
        if (sessionOpt.isPresent()) {
            List<QueueEntryDto> entries = queueStore.findEntriesBySession(sessionOpt.get().sessionId());
            nowServingSerial = findNowServingSerial(entries);
            if (appointment.status() == AppointmentStatus.CHECKED_IN) {
                activeAhead = (int) entries.stream()
                        .filter(e -> e.status() == QueueEntryStatus.SERVING
                                || e.status() == QueueEntryStatus.WAITING)
                        .count();
            }
        }

        String ownQueueStatus;
        Integer estimatedWait = null;
        String estimateLabel;
        String estimateNote;

        if (appointment.status() == AppointmentStatus.CHECKED_IN) {
            ownQueueStatus = "AWAITING_SERIAL";
            if (activeAhead != null) {
                estimatedWait = activeAhead * slotMinutes;
            }
            estimateLabel = "Estimated wait (approximate — serial pending)";
            estimateNote = "You are checked in. A serial number will be assigned shortly; actual wait times may vary.";
        } else if (appointment.status() == AppointmentStatus.BOOKED
                || appointment.status() == AppointmentStatus.ACCEPTED) {
            ownQueueStatus = "NOT_CHECKED_IN";
            estimateLabel = "Check in required before queue tracking begins";
            estimateNote = "Please check in at the hospital desk on arrival to receive a queue serial.";
        } else {
            ownQueueStatus = appointment.status().name();
            estimateLabel = "Queue tracking inactive (" + appointment.status().name() + ")";
            estimateNote = "This appointment is no longer active in the queue.";
        }

        return new LiveQueueStatusDto(
                appointment.id(),
                appointment.bookingReference(),
                appointment.doctorId(),
                appointment.doctorName(),
                appointment.department(),
                appointment.appointmentDate(),
                appointment.slotStart() == null ? null : appointment.slotStart().format(TIME_FORMAT),
                appointment.slotEnd() == null ? null : appointment.slotEnd().format(TIME_FORMAT),
                appointment.timeZone(),
                appointment.status(),
                sessionOpt.isPresent(),
                null,
                ownQueueStatus,
                nowServingSerial,
                activeAhead,
                estimatedWait,
                estimateLabel,
                estimateNote,
                pollSeconds,
                hospitalClock.instant());
    }

    private Integer findNowServingSerial(List<QueueEntryDto> entries) {
        return entries.stream()
                .filter(e -> e.status() == QueueEntryStatus.SERVING)
                .map(QueueEntryDto::serialNumber)
                .findFirst()
                .orElse(null);
    }

    private int resolveSlotDurationMinutes(UUID doctorId) {
        try {
            Optional<DoctorScheduleSnapshot> snapshot = scheduleClient.fetchDoctorSchedule(doctorId);
            if (snapshot.isPresent() && snapshot.get().slotDurationMinutes() != null
                    && snapshot.get().slotDurationMinutes() > 0) {
                return snapshot.get().slotDurationMinutes();
            }
        } catch (RuntimeException ignored) {
        }
        return Math.max(properties.getDefaultSlotMinutes(), 5);
    }
}
