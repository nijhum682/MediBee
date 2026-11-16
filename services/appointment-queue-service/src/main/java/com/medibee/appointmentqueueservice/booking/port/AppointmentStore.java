package com.medibee.appointmentqueueservice.booking.port;

import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for creating, reading, checking in, and cancelling appointments in appointment_db.
 */
public interface AppointmentStore {

    AppointmentRecord createBooking(AppointmentRecord candidate);

    Optional<AppointmentRecord> findById(UUID appointmentId);

    List<AppointmentRecord> findByPatientId(UUID patientId);

    AppointmentRecord saveCancellation(UUID appointmentId, String cancellationReason, Instant cancelledAt);

    AppointmentRecord saveCheckIn(UUID appointmentId, UUID checkedInBy, Instant checkedInAt);

    List<AppointmentRecord> findForCheckIn(LocalDate date, UUID doctorId, String query);
}
