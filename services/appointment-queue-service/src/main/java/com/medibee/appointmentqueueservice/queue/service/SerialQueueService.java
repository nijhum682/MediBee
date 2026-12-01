package com.medibee.appointmentqueueservice.queue.service;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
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
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.queue.model.DoctorUpcomingAppointmentDto;
import com.medibee.appointmentqueueservice.queue.model.QueueBoardResponse;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.model.QueueEventDto;
import com.medibee.appointmentqueueservice.queue.model.QueueSessionRecord;
import com.medibee.appointmentqueueservice.queue.port.QueueStore;
import com.medibee.appointmentqueueservice.queue.strategy.SerialOrderQueueStrategy;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import com.medibee.appointmentqueueservice.security.UserRole;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Manages doctor queue sessions, concurrency-safe serial issuance, call-next, skip, and complete
 * with strict per-doctor / assigned-assistant isolation and auditable events.
 */
@Service
public class SerialQueueService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final QueueStore queueStore;
    private final AppointmentStore appointmentStore;
    private final DoctorAssignmentClient assignmentClient;
    private final DoctorScheduleClient scheduleClient;
    private final SerialOrderQueueStrategy queueStrategy;
    private final AppointmentProperties properties;
    private final Clock hospitalClock;
    private final DoctorAvailabilityService availabilityService;

    public SerialQueueService(
            QueueStore queueStore,
            AppointmentStore appointmentStore,
            DoctorAssignmentClient assignmentClient,
            DoctorScheduleClient scheduleClient,
            SerialOrderQueueStrategy queueStrategy,
            AppointmentProperties properties,
            Clock hospitalClock) {
        this(queueStore, appointmentStore, assignmentClient, scheduleClient,
                queueStrategy, properties, hospitalClock, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public SerialQueueService(
            QueueStore queueStore,
            AppointmentStore appointmentStore,
            DoctorAssignmentClient assignmentClient,
            DoctorScheduleClient scheduleClient,
            SerialOrderQueueStrategy queueStrategy,
            AppointmentProperties properties,
            Clock hospitalClock,
            DoctorAvailabilityService availabilityService) {
        this.queueStore = queueStore;
        this.appointmentStore = appointmentStore;
        this.assignmentClient = assignmentClient;
        this.scheduleClient = scheduleClient;
        this.queueStrategy = queueStrategy;
        this.properties = properties;
        this.hospitalClock = hospitalClock;
        this.availabilityService = availabilityService;
    }

    public QueueBoardResponse createOrOpenSession(
            CallerPrincipal actor, UUID requestedDoctorId, LocalDate requestedDate) {
        UUID doctorId = resolveAndAuthorizeDoctorId(actor, requestedDoctorId);
        LocalDate date = resolveDate(requestedDate);
        QueueSessionRecord session = queueStore.getOrCreateSession(doctorId, date, actor, hospitalClock.instant());
        return buildBoard(doctorId, date, Optional.of(session));
    }

    public QueueBoardResponse getCurrentQueueBoard(
            CallerPrincipal actor, UUID requestedDoctorId, LocalDate requestedDate) {
        UUID doctorId = resolveAndAuthorizeDoctorId(actor, requestedDoctorId);
        LocalDate date = resolveDate(requestedDate);
        Optional<QueueSessionRecord> session = queueStore.findSession(doctorId, date);
        return buildBoard(doctorId, date, session);
    }

    public List<DoctorUpcomingAppointmentDto> getDoctorUpcomingAppointments(
            CallerPrincipal actor, UUID requestedDoctorId, LocalDate requestedDate) {
        if (actor.role() != UserRole.DOCTOR && actor.role() != UserRole.ADMIN) {
            throw new ForbiddenBookingException("Only doctors may view their upcoming appointment list");
        }
        UUID doctorId = resolveAndAuthorizeDoctorId(actor, requestedDoctorId);
        LocalDate date = resolveDate(requestedDate);

        Optional<QueueSessionRecord> sessionOpt = queueStore.findSession(doctorId, date);
        Map<UUID, QueueEntryDto> entriesByAppointment = sessionOpt
                .map(session -> queueStore.findEntriesBySession(session.sessionId()).stream()
                        .collect(Collectors.toMap(
                                QueueEntryDto::appointmentId,
                                Function.identity(),
                                (first, second) -> second)))
                .orElse(Map.of());

        return appointmentStore.findForCheckIn(date, doctorId, null).stream()
                .filter(record -> record.status() == AppointmentStatus.ACCEPTED
                        || record.status() == AppointmentStatus.CHECKED_IN
                        || record.status() == AppointmentStatus.IN_QUEUE)
                .map(record -> {
                    QueueEntryDto entry = entriesByAppointment.get(record.id());
                    return new DoctorUpcomingAppointmentDto(
                            record.id(),
                            record.bookingReference(),
                            record.doctorId(),
                            record.patientId(),
                            record.appointmentDate(),
                            record.slotStart() == null ? null : record.slotStart().format(TIME_FORMAT),
                            record.slotEnd() == null ? null : record.slotEnd().format(TIME_FORMAT),
                            record.status(),
                            record.reason(),
                            entry != null ? entry.serialNumber() : null,
                            entry != null ? entry.status().name() : null);
                })
                .sorted(java.util.Comparator
                        .comparing(DoctorUpcomingAppointmentDto::serialNumber,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder()))
                        .thenComparing(DoctorUpcomingAppointmentDto::slotStart,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                .toList();
    }

    @org.springframework.transaction.annotation.Transactional
    public synchronized QueueEntryDto approveDateRequest(CallerPrincipal staff, UUID appointmentId,
            java.time.LocalTime windowStart) {
        AppointmentRecord appointment = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        if (staff.role() != UserRole.ASSISTANT) {
            throw new ForbiddenBookingException("Only the assigned assistant can approve a request");
        }
        authorizeDoctorAccess(staff, appointment.doctorId());
        var existingSerial = queueStore.findEntryByAppointmentId(appointmentId);
        if (existingSerial.isPresent()) {
            return existingSerial.get();
        }
        if (appointment.status() == AppointmentStatus.ACCEPTED && appointment.slotStart() != null) {
            return queueStore.issueSerial(appointment.doctorId(), appointment.appointmentDate(),
                    appointment, staff, hospitalClock.instant());
        }
        var window = scheduleClient.fetchDoctorSchedule(appointment.doctorId()).stream()
                .flatMap(schedule -> schedule.windows().stream())
                .filter(item -> item.dayOfWeek() == appointment.appointmentDate().getDayOfWeek()
                        && item.startTime().equals(windowStart))
                .findFirst().orElseThrow(() -> new SlotConflictException("Choose a published schedule window"));
        var eligibleSlots = availabilityService.getAvailability(appointment.doctorId(), appointment.appointmentDate())
                .slots().stream()
                .filter(item -> !LocalTime.parse(item.startTime()).isBefore(window.startTime())
                        && !LocalTime.parse(item.endTime()).isAfter(window.endTime()))
                .toList();
        var existingSlot = eligibleSlots.stream()
                .filter(item -> item.startAt().toInstant().isAfter(hospitalClock.instant()))
                .filter(item -> LocalTime.parse(item.startTime()).equals(appointment.slotStart())
                        && LocalTime.parse(item.endTime()).equals(appointment.slotEnd()))
                .findFirst();
        var slot = existingSlot.or(() -> eligibleSlots.stream().filter(item -> item.selectable()).findFirst())
                .orElseThrow(() -> new SlotConflictException("No open slots in this schedule window"));
        var assigned = appointmentStore.assignRequestedSlot(appointmentId,
                java.time.LocalTime.parse(slot.startTime()), java.time.LocalTime.parse(slot.endTime()), hospitalClock.instant());
        return queueStore.issueSerial(assigned.doctorId(), assigned.appointmentDate(),
                assigned, staff, hospitalClock.instant());
    }

    public QueueEntryDto issueSerial(CallerPrincipal actor, UUID appointmentId) {
        AppointmentRecord appointment = appointmentStore.findById(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));

        authorizeDoctorAccess(actor, appointment.doctorId());

        if (appointment.status() != AppointmentStatus.CHECKED_IN) {
            throw new SlotConflictException(
                    "Only CHECKED_IN appointments can receive a queue serial (current status: "
                            + appointment.status() + ")");
        }

        return queueStore.issueSerial(
                appointment.doctorId(),
                appointment.appointmentDate(),
                appointment,
                actor,
                hospitalClock.instant());
    }

    public QueueEntryDto callNext(CallerPrincipal actor, UUID sessionId) {
        QueueSessionRecord session = queueStore.findSessionById(sessionId)
                .orElseThrow(() -> new QueueNotFoundException("Queue session not found: " + sessionId));

        authorizeDoctorAccess(actor, session.doctorId());

        List<QueueEntryDto> entries = queueStore.findEntriesBySession(sessionId);
        QueueEntryDto nextEntry = queueStrategy.selectNext(entries)
                .orElseThrow(() -> new SlotConflictException("No waiting patients in the queue"));

        return queueStore.markServing(sessionId, nextEntry.entryId(), actor, hospitalClock.instant());
    }

    public QueueEntryDto skipEntry(CallerPrincipal actor, UUID entryId, String reason) {
        QueueEntryDto entry = queueStore.findEntryById(entryId)
                .orElseThrow(() -> new QueueNotFoundException("Queue entry not found: " + entryId));

        authorizeDoctorAccess(actor, entry.doctorId());
        return queueStore.skipEntry(entryId, reason, actor, hospitalClock.instant());
    }

    public QueueEntryDto completeVisit(CallerPrincipal actor, UUID appointmentId) {
        if (actor.role() != UserRole.DOCTOR) {
            throw new ForbiddenBookingException("Only the treating doctor can finish the visit");
        }
        QueueEntryDto entry = queueStore.findEntryByAppointmentId(appointmentId)
                .orElseThrow(() -> new QueueNotFoundException("The visit has no queue entry"));
        authorizeDoctorAccess(actor, entry.doctorId());
        if (entry.status() == QueueEntryStatus.COMPLETED) {
            return entry;
        }
        if (entry.status() == QueueEntryStatus.WAITING) {
            List<QueueEntryDto> currentEntries = queueStore.findEntriesBySession(entry.sessionId());
            boolean hasServing = currentEntries.stream()
                    .anyMatch(e -> e.status() == QueueEntryStatus.SERVING);
            if (!hasServing) {
                entry = queueStore.markServing(entry.sessionId(), entry.entryId(), actor, hospitalClock.instant());
            }
        }
        QueueEntryDto completed = queueStore.completeEntry(entry.entryId(), null, actor, hospitalClock.instant());
        List<QueueEntryDto> entries = queueStore.findEntriesBySession(completed.sessionId());
        boolean alreadyServing = entries.stream().anyMatch(e -> e.status() == QueueEntryStatus.SERVING);
        if (!alreadyServing) {
            queueStrategy.selectNext(entries).ifPresent(nextEntry ->
                    queueStore.markServing(completed.sessionId(), nextEntry.entryId(), actor, hospitalClock.instant()));
        }
        return completed;
    }

    public QueueEntryDto completeEntry(CallerPrincipal actor, UUID entryId, String reason) {
        QueueEntryDto entry = queueStore.findEntryById(entryId)
                .orElseThrow(() -> new QueueNotFoundException("Queue entry not found: " + entryId));

        authorizeDoctorAccess(actor, entry.doctorId());
        return queueStore.completeEntry(entryId, reason, actor, hospitalClock.instant());
    }

    private UUID resolveAndAuthorizeDoctorId(CallerPrincipal actor, UUID requestedDoctorId) {
        if (actor.role() == UserRole.DOCTOR) {
            if (requestedDoctorId != null && !requestedDoctorId.equals(actor.userId())) {
                throw new ForbiddenBookingException("Doctors may only access or control their own queue");
            }
            return actor.userId();
        }
        if (actor.role() == UserRole.ASSISTANT) {
            UUID assignedDoctorId = assignmentClient.findAssignedDoctorId(actor.userId())
                    .orElseThrow(() -> new ForbiddenBookingException(
                            "Assistant is not assigned to an active doctor"));
            if (requestedDoctorId != null && !requestedDoctorId.equals(assignedDoctorId)) {
                throw new ForbiddenBookingException("Another doctor's assistant cannot access or change this queue");
            }
            return assignedDoctorId;
        }
        if (actor.role() == UserRole.ADMIN) {
            if (requestedDoctorId == null) {
                throw new InvalidAvailabilityRequestException("doctorId is required for ADMIN queue requests");
            }
            return requestedDoctorId;
        }
        throw new ForbiddenBookingException("Insufficient permissions for queue operations");
    }

    private void authorizeDoctorAccess(CallerPrincipal actor, UUID doctorId) {
        if (actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor.role() == UserRole.DOCTOR) {
            if (!actor.userId().equals(doctorId)) {
                throw new ForbiddenBookingException("Doctors may only modify their own queue");
            }
            return;
        }
        if (actor.role() == UserRole.ASSISTANT) {
            if (!assignmentClient.isAssistantAssignedToDoctor(actor.userId(), doctorId)) {
                throw new ForbiddenBookingException(
                        "Another doctor's assistant cannot change this queue");
            }
            return;
        }
        throw new ForbiddenBookingException("Insufficient permissions for queue operations");
    }

    private LocalDate resolveDate(LocalDate requestedDate) {
        return requestedDate != null
                ? requestedDate
                : LocalDate.now(hospitalClock.withZone(ZoneId.of(properties.getZoneId())));
    }

    private QueueBoardResponse buildBoard(
            UUID doctorId, LocalDate date, Optional<QueueSessionRecord> sessionOpt) {

        String doctorName = "Doctor (" + doctorId.toString().substring(0, 8) + ")";
        String department = "General";
        try {
            Optional<DoctorScheduleSnapshot> snapshot = scheduleClient.fetchDoctorSchedule(doctorId);
            if (snapshot.isPresent()) {
                doctorName = snapshot.get().doctorName();
                department = snapshot.get().department();
            }
        } catch (RuntimeException ignored) {
        }

        List<CheckInAppointmentDto> readyForSerial = appointmentStore.findForCheckIn(date, doctorId, null)
                .stream()
                .filter(record -> record.status() == AppointmentStatus.CHECKED_IN)
                .map(this::toCheckInDto)
                .toList();

        if (sessionOpt.isEmpty()) {
            return new QueueBoardResponse(
                    null,
                    doctorId,
                    doctorName,
                    department,
                    date,
                    false,
                    "NOT_OPENED",
                    1,
                    null,
                    List.of(),
                    readyForSerial,
                    List.of());
        }

        QueueSessionRecord session = sessionOpt.get();
        List<QueueEntryDto> entries = queueStore.findEntriesBySession(session.sessionId());
        QueueEntryDto nowServing = entries.stream()
                .filter(entry -> entry.status() == QueueEntryStatus.SERVING)
                .findFirst()
                .orElse(null);
        List<QueueEventDto> events = queueStore.findEventsBySession(session.sessionId());

        return new QueueBoardResponse(
                session.sessionId(),
                doctorId,
                doctorName,
                department,
                date,
                true,
                session.status().name(),
                session.nextSerial(),
                nowServing,
                entries,
                readyForSerial,
                events);
    }

    private CheckInAppointmentDto toCheckInDto(AppointmentRecord record) {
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
