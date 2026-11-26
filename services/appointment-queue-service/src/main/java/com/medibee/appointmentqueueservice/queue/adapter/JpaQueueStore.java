package com.medibee.appointmentqueueservice.queue.adapter;

import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.domain.QueueEntryEntity;
import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.domain.QueueEventEntity;
import com.medibee.appointmentqueueservice.domain.QueueEventType;
import com.medibee.appointmentqueueservice.domain.QueueSessionEntity;
import com.medibee.appointmentqueueservice.domain.QueueSessionStatus;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.model.QueueEventDto;
import com.medibee.appointmentqueueservice.queue.model.QueueSessionRecord;
import com.medibee.appointmentqueueservice.queue.port.QueueStore;
import com.medibee.appointmentqueueservice.queue.service.QueueNotFoundException;
import com.medibee.appointmentqueueservice.repository.QueueEntryRepository;
import com.medibee.appointmentqueueservice.repository.QueueEventRepository;
import com.medibee.appointmentqueueservice.repository.QueueSessionRepository;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL/JPA implementation of QueueStore using pessimistic session locking and unique constraints.
 */
@Component
@Profile("!local")
public class JpaQueueStore implements QueueStore {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final QueueSessionRepository sessionRepository;
    private final QueueEntryRepository entryRepository;
    private final QueueEventRepository eventRepository;
    private final AppointmentStore appointmentStore;

    public JpaQueueStore(
            QueueSessionRepository sessionRepository,
            QueueEntryRepository entryRepository,
            QueueEventRepository eventRepository,
            AppointmentStore appointmentStore) {
        this.sessionRepository = sessionRepository;
        this.entryRepository = entryRepository;
        this.eventRepository = eventRepository;
        this.appointmentStore = appointmentStore;
    }

    @Override
    @Transactional
    public QueueSessionRecord getOrCreateSession(
            UUID doctorId, LocalDate date, CallerPrincipal actor, Instant now) {
        return toSessionRecord(getOrCreateEntity(doctorId, date, actor, now));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QueueSessionRecord> findSession(UUID doctorId, LocalDate date) {
        return sessionRepository.findByDoctorIdAndSessionDate(doctorId, date).map(this::toSessionRecord);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QueueSessionRecord> findSessionById(UUID sessionId) {
        return sessionRepository.findById(sessionId).map(this::toSessionRecord);
    }

    @Override
    @Transactional
    public QueueEntryDto issueSerial(
            UUID doctorId,
            LocalDate date,
            AppointmentRecord appointment,
            CallerPrincipal actor,
            Instant now) {

        if (entryRepository.findByAppointmentId(appointment.id()).isPresent()) {
            throw new SlotConflictException("Serial already issued for this appointment");
        }
        appointmentStore.transitionQueueStatus(
                appointment.id(), AppointmentStatus.CHECKED_IN, AppointmentStatus.IN_QUEUE, now);

        QueueSessionEntity sessionRef = getOrCreateEntity(doctorId, date, actor, now);
        QueueSessionEntity lockedSession = sessionRepository.findByIdForUpdate(sessionRef.getId())
                .orElseThrow(() -> new QueueNotFoundException("Queue session not found: " + sessionRef.getId()));

        int serial = lockedSession.allocateSerial(now);
        sessionRepository.saveAndFlush(lockedSession);

        var entry = new QueueEntryEntity(
                UUID.randomUUID(),
                lockedSession.getId(),
                appointment.id(),
                appointment.bookingReference(),
                appointment.doctorId(),
                appointment.patientId(),
                appointment.slotStart(),
                appointment.slotEnd(),
                serial,
                now);
        try {
            QueueEntryEntity saved = entryRepository.saveAndFlush(entry);
            saveEvent(
                    lockedSession.getId(),
                    saved.getId(),
                    saved.getAppointmentId(),
                    saved.getSerialNumber(),
                    QueueEventType.SERIAL_ISSUED,
                    actor,
                    "Issued serial #" + serial + " for " + saved.getBookingReference(),
                    now);
            return toEntryDto(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new SlotConflictException("Concurrent serial issuance conflict; please retry");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueEntryDto> findEntriesBySession(UUID sessionId) {
        return entryRepository.findBySessionIdOrderBySerialNumberAsc(sessionId).stream()
                .map(this::toEntryDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QueueEntryDto> findEntryById(UUID entryId) {
        return entryRepository.findById(entryId).map(this::toEntryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QueueEntryDto> findEntryByAppointmentId(UUID appointmentId) {
        return entryRepository.findByAppointmentId(appointmentId).map(this::toEntryDto);
    }

    @Override
    @Transactional
    public QueueEntryDto markServing(UUID sessionId, UUID entryId, CallerPrincipal actor, Instant now) {
        sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new QueueNotFoundException("Queue session not found: " + sessionId));

        boolean alreadyServing = entryRepository.findBySessionIdOrderBySerialNumberAsc(sessionId).stream()
                .anyMatch(e -> e.getStatus() == QueueEntryStatus.SERVING);
        if (alreadyServing) {
            throw new SlotConflictException("Complete or skip the current patient before calling next");
        }

        QueueEntryEntity entity = entryRepository.findById(entryId)
                .orElseThrow(() -> new QueueNotFoundException("Queue entry not found: " + entryId));
        if (entity.getStatus() != QueueEntryStatus.WAITING) {
            throw new SlotConflictException("Only WAITING serials can be called next");
        }

        entity.markServing(now);
        QueueEntryEntity saved = entryRepository.saveAndFlush(entity);
        saveEvent(
                sessionId,
                saved.getId(),
                saved.getAppointmentId(),
                saved.getSerialNumber(),
                QueueEventType.CALLED_NEXT,
                actor,
                "Called serial #" + saved.getSerialNumber() + " (" + saved.getBookingReference() + ")",
                now);
        return toEntryDto(saved);
    }

    @Override
    @Transactional
    public QueueEntryDto skipEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now) {
        QueueEntryEntity entity = entryRepository.findById(entryId)
                .orElseThrow(() -> new QueueNotFoundException("Queue entry not found: " + entryId));
        if (entity.getStatus() != QueueEntryStatus.WAITING && entity.getStatus() != QueueEntryStatus.SERVING) {
            throw new SlotConflictException("Cannot skip queue entry in status " + entity.getStatus());
        }

        entity.markSkipped(now);
        QueueEntryEntity saved = entryRepository.saveAndFlush(entity);
        String details = reason != null && !reason.isBlank()
                ? "Skipped serial #" + saved.getSerialNumber() + ": " + reason.trim()
                : "Skipped serial #" + saved.getSerialNumber();
        saveEvent(
                saved.getSessionId(),
                saved.getId(),
                saved.getAppointmentId(),
                saved.getSerialNumber(),
                QueueEventType.SKIPPED,
                actor,
                details,
                now);
        return toEntryDto(saved);
    }

    @Override
    @Transactional
    public QueueEntryDto completeEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now) {
        QueueEntryEntity entity = entryRepository.findById(entryId)
                .orElseThrow(() -> new QueueNotFoundException("Queue entry not found: " + entryId));
        if (entity.getStatus() != QueueEntryStatus.SERVING) {
            throw new SlotConflictException("Only a SERVING patient can be marked COMPLETED");
        }

        appointmentStore.transitionQueueStatus(
                entity.getAppointmentId(), AppointmentStatus.IN_QUEUE, AppointmentStatus.COMPLETED, now);

        entity.markCompleted(now);
        QueueEntryEntity saved = entryRepository.saveAndFlush(entity);
        String details = reason != null && !reason.isBlank()
                ? "Completed serial #" + saved.getSerialNumber() + ": " + reason.trim()
                : "Completed serial #" + saved.getSerialNumber();
        saveEvent(
                saved.getSessionId(),
                saved.getId(),
                saved.getAppointmentId(),
                saved.getSerialNumber(),
                QueueEventType.COMPLETED,
                actor,
                details,
                now);
        return toEntryDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QueueEventDto> findEventsBySession(UUID sessionId) {
        return eventRepository.findBySessionIdOrderByOccurredAtDesc(sessionId).stream()
                .map(e -> new QueueEventDto(
                        e.getId(),
                        e.getSessionId(),
                        e.getEntryId(),
                        e.getAppointmentId(),
                        e.getSerialNumber(),
                        e.getEventType(),
                        e.getActorId(),
                        e.getActorRole(),
                        e.getDetails(),
                        e.getOccurredAt()))
                .toList();
    }

    private QueueSessionEntity getOrCreateEntity(
            UUID doctorId, LocalDate date, CallerPrincipal actor, Instant now) {
        Optional<QueueSessionEntity> existing = sessionRepository.findByDoctorIdAndSessionDate(doctorId, date);
        if (existing.isPresent()) {
            return existing.get();
        }
        var created = new QueueSessionEntity(
                UUID.randomUUID(), doctorId, date, QueueSessionStatus.OPEN, 1, actor.userId(), now);
        try {
            QueueSessionEntity saved = sessionRepository.saveAndFlush(created);
            saveEvent(
                    saved.getId(),
                    null,
                    null,
                    null,
                    QueueEventType.SESSION_CREATED,
                    actor,
                    "Opened queue session for " + date,
                    now);
            return saved;
        } catch (DataIntegrityViolationException ex) {
            return sessionRepository.findByDoctorIdAndSessionDate(doctorId, date)
                    .orElseThrow(() -> ex);
        }
    }

    private void saveEvent(
            UUID sessionId,
            UUID entryId,
            UUID appointmentId,
            Integer serialNumber,
            QueueEventType eventType,
            CallerPrincipal actor,
            String details,
            Instant occurredAt) {
        eventRepository.save(new QueueEventEntity(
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

    private QueueSessionRecord toSessionRecord(QueueSessionEntity entity) {
        return new QueueSessionRecord(
                entity.getId(),
                entity.getDoctorId(),
                entity.getSessionDate(),
                entity.getStatus(),
                entity.getNextSerial(),
                entity.getCreatedBy(),
                entity.getCreatedAt());
    }

    private QueueEntryDto toEntryDto(QueueEntryEntity entity) {
        return new QueueEntryDto(
                entity.getId(),
                entity.getSessionId(),
                entity.getAppointmentId(),
                entity.getBookingReference(),
                entity.getDoctorId(),
                entity.getPatientId(),
                entity.getSerialNumber(),
                entity.getStatus(),
                entity.getSlotStart().format(TIME_FORMAT),
                entity.getSlotEnd().format(TIME_FORMAT),
                entity.getCalledAt(),
                entity.getCompletedAt());
    }
}
