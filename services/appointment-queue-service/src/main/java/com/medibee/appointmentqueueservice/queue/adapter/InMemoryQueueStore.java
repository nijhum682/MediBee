package com.medibee.appointmentqueueservice.queue.adapter;

import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.domain.QueueEventType;
import com.medibee.appointmentqueueservice.domain.QueueSessionStatus;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.model.QueueEventDto;
import com.medibee.appointmentqueueservice.queue.model.QueueSessionRecord;
import com.medibee.appointmentqueueservice.queue.port.QueueStore;
import com.medibee.appointmentqueueservice.queue.service.QueueNotFoundException;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Thread-safe in-memory QueueStore for the database-free local profile.
 */
@Component
@Profile("local")
public class InMemoryQueueStore implements QueueStore {

    private record SessionKey(UUID doctorId, LocalDate date) {
    }

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final AppointmentStore appointmentStore;
    private final Map<SessionKey, QueueSessionRecord> sessionsByKey = new ConcurrentHashMap<>();
    private final Map<UUID, QueueSessionRecord> sessionsById = new ConcurrentHashMap<>();
    private final Map<UUID, QueueEntryDto> entriesById = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> entryIdByAppointment = new ConcurrentHashMap<>();
    private final Map<UUID, List<QueueEventDto>> eventsBySession = new ConcurrentHashMap<>();
    private final Object queueLock = new Object();

    public InMemoryQueueStore(AppointmentStore appointmentStore) {
        this.appointmentStore = appointmentStore;
    }

    @Override
    public QueueSessionRecord getOrCreateSession(
            UUID doctorId, LocalDate date, CallerPrincipal actor, Instant now) {
        synchronized (queueLock) {
            return getOrCreateInternal(doctorId, date, actor, now);
        }
    }

    @Override
    public Optional<QueueSessionRecord> findSession(UUID doctorId, LocalDate date) {
        return Optional.ofNullable(sessionsByKey.get(new SessionKey(doctorId, date)));
    }

    @Override
    public Optional<QueueSessionRecord> findSessionById(UUID sessionId) {
        return Optional.ofNullable(sessionsById.get(sessionId));
    }

    @Override
    public QueueEntryDto issueSerial(
            UUID doctorId,
            LocalDate date,
            AppointmentRecord appointment,
            CallerPrincipal actor,
            Instant now) {

        synchronized (queueLock) {
            if (entryIdByAppointment.containsKey(appointment.id())) {
                throw new SlotConflictException("Serial already issued for this appointment");
            }
            appointmentStore.transitionQueueStatus(
                    appointment.id(), AppointmentStatus.CHECKED_IN, AppointmentStatus.IN_QUEUE, now);

            QueueSessionRecord session = getOrCreateInternal(doctorId, date, actor, now);
            int serialNumber = session.nextSerial();

            var updatedSession = new QueueSessionRecord(
                    session.sessionId(),
                    session.doctorId(),
                    session.sessionDate(),
                    session.status(),
                    serialNumber + 1,
                    session.createdBy(),
                    session.createdAt());
            sessionsByKey.put(new SessionKey(doctorId, date), updatedSession);
            sessionsById.put(session.sessionId(), updatedSession);

            UUID entryId = UUID.randomUUID();
            var entry = new QueueEntryDto(
                    entryId,
                    session.sessionId(),
                    appointment.id(),
                    appointment.bookingReference(),
                    appointment.doctorId(),
                    appointment.patientId(),
                    serialNumber,
                    QueueEntryStatus.WAITING,
                    appointment.slotStart().format(TIME_FORMAT),
                    appointment.slotEnd().format(TIME_FORMAT),
                    null,
                    null);
            entriesById.put(entryId, entry);
            entryIdByAppointment.put(appointment.id(), entryId);

            recordEvent(
                    session.sessionId(),
                    entryId,
                    appointment.id(),
                    serialNumber,
                    QueueEventType.SERIAL_ISSUED,
                    actor,
                    "Issued serial #" + serialNumber + " for " + appointment.bookingReference(),
                    now);
            return entry;
        }
    }

    @Override
    public List<QueueEntryDto> findEntriesBySession(UUID sessionId) {
        return entriesById.values().stream()
                .filter(entry -> entry.sessionId().equals(sessionId))
                .sorted(Comparator.comparingInt(QueueEntryDto::serialNumber))
                .toList();
    }

    @Override
    public Optional<QueueEntryDto> findEntryById(UUID entryId) {
        return Optional.ofNullable(entriesById.get(entryId));
    }

    @Override
    public Optional<QueueEntryDto> findEntryByAppointmentId(UUID appointmentId) {
        UUID entryId = entryIdByAppointment.get(appointmentId);
        return entryId == null ? Optional.empty() : Optional.ofNullable(entriesById.get(entryId));
    }

    @Override
    public QueueEntryDto markServing(UUID sessionId, UUID entryId, CallerPrincipal actor, Instant now) {
        synchronized (queueLock) {
            boolean alreadyServing = entriesById.values().stream()
                    .anyMatch(e -> e.sessionId().equals(sessionId) && e.status() == QueueEntryStatus.SERVING);
            if (alreadyServing) {
                throw new SlotConflictException("Complete or skip the current patient before calling next");
            }

            QueueEntryDto entry = requireEntry(entryId);
            if (entry.status() != QueueEntryStatus.WAITING) {
                throw new SlotConflictException("Only WAITING serials can be called next");
            }

            var updated = new QueueEntryDto(
                    entry.entryId(),
                    entry.sessionId(),
                    entry.appointmentId(),
                    entry.bookingReference(),
                    entry.doctorId(),
                    entry.patientId(),
                    entry.serialNumber(),
                    QueueEntryStatus.SERVING,
                    entry.slotStart(),
                    entry.slotEnd(),
                    now,
                    null);
            entriesById.put(entryId, updated);

            recordEvent(
                    sessionId,
                    entryId,
                    entry.appointmentId(),
                    entry.serialNumber(),
                    QueueEventType.CALLED_NEXT,
                    actor,
                    "Called serial #" + entry.serialNumber() + " (" + entry.bookingReference() + ")",
                    now);
            return updated;
        }
    }

    @Override
    public QueueEntryDto skipEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now) {
        synchronized (queueLock) {
            QueueEntryDto entry = requireEntry(entryId);
            if (entry.status() != QueueEntryStatus.WAITING && entry.status() != QueueEntryStatus.SERVING) {
                throw new SlotConflictException("Cannot skip queue entry in status " + entry.status());
            }

            var updated = new QueueEntryDto(
                    entry.entryId(),
                    entry.sessionId(),
                    entry.appointmentId(),
                    entry.bookingReference(),
                    entry.doctorId(),
                    entry.patientId(),
                    entry.serialNumber(),
                    QueueEntryStatus.SKIPPED,
                    entry.slotStart(),
                    entry.slotEnd(),
                    entry.calledAt(),
                    null);
            entriesById.put(entryId, updated);

            String details = reason != null && !reason.isBlank()
                    ? "Skipped serial #" + entry.serialNumber() + ": " + reason.trim()
                    : "Skipped serial #" + entry.serialNumber();
            recordEvent(
                    entry.sessionId(),
                    entryId,
                    entry.appointmentId(),
                    entry.serialNumber(),
                    QueueEventType.SKIPPED,
                    actor,
                    details,
                    now);
            return updated;
        }
    }

    @Override
    public QueueEntryDto completeEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now) {
        synchronized (queueLock) {
            QueueEntryDto entry = requireEntry(entryId);
            if (entry.status() != QueueEntryStatus.SERVING) {
                throw new SlotConflictException("Only a SERVING patient can be marked COMPLETED");
            }

            appointmentStore.transitionQueueStatus(
                    entry.appointmentId(), AppointmentStatus.IN_QUEUE, AppointmentStatus.COMPLETED, now);

            var updated = new QueueEntryDto(
                    entry.entryId(),
                    entry.sessionId(),
                    entry.appointmentId(),
                    entry.bookingReference(),
                    entry.doctorId(),
                    entry.patientId(),
                    entry.serialNumber(),
                    QueueEntryStatus.COMPLETED,
                    entry.slotStart(),
                    entry.slotEnd(),
                    entry.calledAt(),
                    now);
            entriesById.put(entryId, updated);

            String details = reason != null && !reason.isBlank()
                    ? "Completed serial #" + entry.serialNumber() + ": " + reason.trim()
                    : "Completed serial #" + entry.serialNumber();
            recordEvent(
                    entry.sessionId(),
                    entryId,
                    entry.appointmentId(),
                    entry.serialNumber(),
                    QueueEventType.COMPLETED,
                    actor,
                    details,
                    now);
            return updated;
        }
    }

    @Override
    public List<QueueEventDto> findEventsBySession(UUID sessionId) {
        List<QueueEventDto> list = eventsBySession.getOrDefault(sessionId, List.of());
        return list.stream()
                .sorted(Comparator.comparing(QueueEventDto::occurredAt).reversed())
                .toList();
    }

    private QueueSessionRecord getOrCreateInternal(
            UUID doctorId, LocalDate date, CallerPrincipal actor, Instant now) {
        var key = new SessionKey(doctorId, date);
        QueueSessionRecord existing = sessionsByKey.get(key);
        if (existing != null) {
            return existing;
        }
        UUID sessionId = UUID.randomUUID();
        var created = new QueueSessionRecord(
                sessionId, doctorId, date, QueueSessionStatus.OPEN, 1, actor.userId(), now);
        sessionsByKey.put(key, created);
        sessionsById.put(sessionId, created);
        recordEvent(
                sessionId,
                null,
                null,
                null,
                QueueEventType.SESSION_CREATED,
                actor,
                "Opened queue session for " + date,
                now);
        return created;
    }

    private QueueEntryDto requireEntry(UUID entryId) {
        QueueEntryDto entry = entriesById.get(entryId);
        if (entry == null) {
            throw new QueueNotFoundException("Queue entry not found: " + entryId);
        }
        return entry;
    }

    private void recordEvent(
            UUID sessionId,
            UUID entryId,
            UUID appointmentId,
            Integer serialNumber,
            QueueEventType eventType,
            CallerPrincipal actor,
            String details,
            Instant occurredAt) {
        eventsBySession.computeIfAbsent(sessionId, ignored -> new CopyOnWriteArrayList<>())
                .add(new QueueEventDto(
                        UUID.randomUUID(),
                        sessionId,
                        entryId,
                        appointmentId,
                        serialNumber,
                        eventType,
                        actor.userId(),
                        actor.role().name(),
                        details,
                        occurredAt));
    }
}
