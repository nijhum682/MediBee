package com.medibee.appointmentqueueservice.queue.port;

import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import com.medibee.appointmentqueueservice.queue.model.QueueEventDto;
import com.medibee.appointmentqueueservice.queue.model.QueueSessionRecord;
import com.medibee.appointmentqueueservice.security.CallerPrincipal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for queue sessions, concurrency-safe serial issuance, and auditable events.
 */
public interface QueueStore {

    QueueSessionRecord getOrCreateSession(UUID doctorId, LocalDate date, CallerPrincipal actor, Instant now);

    Optional<QueueSessionRecord> findSession(UUID doctorId, LocalDate date);

    Optional<QueueSessionRecord> findSessionById(UUID sessionId);

    QueueEntryDto issueSerial(
            UUID doctorId,
            LocalDate date,
            AppointmentRecord appointment,
            CallerPrincipal actor,
            Instant now);

    List<QueueEntryDto> findEntriesBySession(UUID sessionId);

    Optional<QueueEntryDto> findEntryById(UUID entryId);

    Optional<QueueEntryDto> findEntryByAppointmentId(UUID appointmentId);

    QueueEntryDto markServing(UUID sessionId, UUID entryId, CallerPrincipal actor, Instant now);

    QueueEntryDto skipEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now);

    QueueEntryDto completeEntry(UUID entryId, String reason, CallerPrincipal actor, Instant now);

    List<QueueEventDto> findEventsBySession(UUID sessionId);
}
