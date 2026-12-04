package com.medibee.appointmentqueueservice.booking.port;

import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for creating, reading, checking in, queuing, and cancelling appointments.
 */
public interface AppointmentStore {

    AppointmentRecord createBooking(AppointmentRecord candidate);

    Optional<AppointmentRecord> findById(UUID appointmentId);

    List<AppointmentRecord> findByPatientId(UUID patientId);

    AppointmentRecord saveCancellation(UUID appointmentId, String cancellationReason, Instant cancelledAt);

    AppointmentRecord assignRequestedSlot(UUID appointmentId, LocalTime start, LocalTime end, Instant now);

    AppointmentRecord saveCheckIn(UUID appointmentId, UUID checkedInBy, Instant checkedInAt);

    AppointmentRecord transitionQueueStatus(
            UUID appointmentId,
            AppointmentStatus expectedStatus,
            AppointmentStatus newStatus,
            Instant updatedAt);

    List<AppointmentRecord> findForCheckIn(LocalDate date, UUID doctorId, String query);
}
