package com.medibee.appointmentqueueservice.booking.adapter;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import com.medibee.appointmentqueueservice.availability.port.BookedSlotReader;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.AppointmentNotFoundException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Thread-safe in-memory AppointmentStore and BookedSlotReader for the database-free local profile.
 */
@Component
@Profile("local")
public class InMemoryAppointmentStore implements AppointmentStore, BookedSlotReader {

    private record DoctorSlotKey(UUID doctorId, LocalDate date, LocalTime startTime) {
    }

    private record PatientSlotKey(UUID patientId, LocalDate date, LocalTime startTime) {
    }

    private final Map<UUID, AppointmentRecord> appointmentsById = new ConcurrentHashMap<>();
    private final Map<DoctorSlotKey, UUID> activeDoctorSlots = new ConcurrentHashMap<>();
    private final Map<PatientSlotKey, UUID> activePatientSlots = new ConcurrentHashMap<>();
    private final Object bookingLock = new Object();

    public InMemoryAppointmentStore(AppointmentProperties properties, Clock hospitalClock) {
        if (properties.isLocalDemoData()) {
            LocalDate today = LocalDate.now(hospitalClock);
            LocalDate tomorrow = today.plusDays(1);
            Instant now = hospitalClock.instant();

            seedDemoBooking(
                    UUID.fromString("11111111-1111-4111-8111-111111111101"),
                    "Dr. Amina Rahman (Demo)",
                    "Cardiology",
                    UUID.fromString("22222222-2222-4222-8222-222222222299"),
                    today,
                    LocalTime.of(9, 30),
                    LocalTime.of(9, 45),
                    properties.getZoneId(),
                    now);
            seedDemoBooking(
                    UUID.fromString("11111111-1111-4111-8111-111111111101"),
                    "Dr. Amina Rahman (Demo)",
                    "Cardiology",
                    UUID.fromString("22222222-2222-4222-8222-222222222298"),
                    tomorrow,
                    LocalTime.of(10, 0),
                    LocalTime.of(10, 15),
                    properties.getZoneId(),
                    now);
            seedDemoBooking(
                    UUID.fromString("11111111-1111-4111-8111-111111111102"),
                    "Dr. Tariq Karim (Demo)",
                    "Neurology",
                    UUID.fromString("22222222-2222-4222-8222-222222222297"),
                    today,
                    LocalTime.of(14, 40),
                    LocalTime.of(15, 0),
                    properties.getZoneId(),
                    now);
            seedDemoBooking(
                    UUID.nameUUIDFromBytes("doctor@medibee.local".getBytes()),
                    "Dr. Nusrat Jahan",
                    "Medicine",
                    UUID.nameUUIDFromBytes("patient@medibee.local".getBytes()),
                    today,
                    LocalTime.of(11, 0),
                    LocalTime.of(11, 15),
                    properties.getZoneId(),
                    now);
        }
    }

    private void seedDemoBooking(
            UUID doctorId,
            String doctorName,
            String department,
            UUID patientId,
            LocalDate date,
            LocalTime start,
            LocalTime end,
            String zoneId,
            Instant now) {
        UUID id = UUID.randomUUID();
        var record = new AppointmentRecord(
                id,
                "MB-DEMO-" + id.toString().substring(0, 6).toUpperCase(),
                doctorId,
                doctorName,
                department,
                patientId,
                date,
                start,
                end,
                zoneId,
                AppointmentStatus.BOOKED,
                "Seeded demo slot",
                null,
                now,
                null);
        createBooking(record);
    }

    @Override
    public AppointmentRecord createBooking(AppointmentRecord candidate) {
        var doctorKey = new DoctorSlotKey(
                candidate.doctorId(), candidate.appointmentDate(), candidate.slotStart());
        var patientKey = new PatientSlotKey(
                candidate.patientId(), candidate.appointmentDate(), candidate.slotStart());

        synchronized (bookingLock) {
            if (candidate.slotStart() == null) {
                appointmentsById.put(candidate.id(), candidate);
                return candidate;
            }
            if (activeDoctorSlots.containsKey(doctorKey)) {
                throw new SlotConflictException("Selected time slot is already booked");
            }
            if (activePatientSlots.containsKey(patientKey)) {
                throw new SlotConflictException("You already have an active appointment at this time");
            }
            appointmentsById.put(candidate.id(), candidate);
            activeDoctorSlots.put(doctorKey, candidate.id());
            activePatientSlots.put(patientKey, candidate.id());
            return candidate;
        }
    }

    @Override
    public Optional<AppointmentRecord> findById(UUID appointmentId) {
        return Optional.ofNullable(appointmentsById.get(appointmentId));
    }

    @Override
    public List<AppointmentRecord> findByPatientId(UUID patientId) {
        return appointmentsById.values().stream()
                .filter(record -> record.patientId().equals(patientId))
                .sorted(Comparator.comparing(AppointmentRecord::appointmentDate).reversed()
                        .thenComparing(Comparator.comparing(AppointmentRecord::slotStart, Comparator.nullsLast(Comparator.naturalOrder())).reversed()))
                .toList();
    }

    @Override
    public AppointmentRecord saveCancellation(UUID appointmentId, String cancellationReason, Instant cancelledAt) {
        synchronized (bookingLock) {
            AppointmentRecord existing = appointmentsById.get(appointmentId);
            if (existing == null) {
                throw new AppointmentNotFoundException("Appointment not found: " + appointmentId);
            }
            if (existing.status() != AppointmentStatus.BOOKED && existing.status() != AppointmentStatus.ACCEPTED) {
                throw new SlotConflictException("Appointment can no longer be cancelled");
            }
            AppointmentRecord updated = existing.cancel(cancellationReason, cancelledAt);
            appointmentsById.put(appointmentId, updated);
            activeDoctorSlots.remove(new DoctorSlotKey(
                    existing.doctorId(), existing.appointmentDate(), existing.slotStart()));
            activePatientSlots.remove(new PatientSlotKey(
                    existing.patientId(), existing.appointmentDate(), existing.slotStart()));
            return updated;
        }
    }

    @Override
    public AppointmentRecord assignRequestedSlot(UUID id, LocalTime start, LocalTime end, Instant now) {
        synchronized (bookingLock) {
            AppointmentRecord request = findById(id)
                    .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
            if (request.status() != AppointmentStatus.BOOKED) {
                throw new SlotConflictException("Request already has a decision");
            }
            var doctorKey = new DoctorSlotKey(request.doctorId(), request.appointmentDate(), start);
            var patientKey = new PatientSlotKey(request.patientId(), request.appointmentDate(), start);
            UUID doctorBooking = activeDoctorSlots.get(doctorKey);
            UUID patientBooking = activePatientSlots.get(patientKey);
            if (doctorBooking != null && !id.equals(doctorBooking)) {
                throw new SlotConflictException("Selected time slot is already booked");
            }
            if (patientBooking != null && !id.equals(patientBooking)) {
                throw new SlotConflictException("Patient already has an appointment at this time");
            }
            if (request.slotStart() != null) {
                activeDoctorSlots.remove(new DoctorSlotKey(request.doctorId(), request.appointmentDate(), request.slotStart()), id);
                activePatientSlots.remove(new PatientSlotKey(request.patientId(), request.appointmentDate(), request.slotStart()), id);
            }
            var assigned = request.assignSlot(start, end);
            appointmentsById.put(id, assigned);
            activeDoctorSlots.put(doctorKey, id);
            activePatientSlots.put(patientKey, id);
            return assigned;
        }
    }

    @Override
    public AppointmentRecord saveCheckIn(UUID appointmentId, UUID checkedInBy, Instant checkedInAt) {
        synchronized (bookingLock) {
            AppointmentRecord existing = appointmentsById.get(appointmentId);
            if (existing == null) {
                throw new AppointmentNotFoundException("Appointment not found: " + appointmentId);
            }
            if (existing.status() == AppointmentStatus.CHECKED_IN) {
                throw new SlotConflictException("Appointment is already checked in");
            }
            if (existing.status() != AppointmentStatus.ACCEPTED) {
                throw new SlotConflictException(
                        "Cannot check in appointment with status " + existing.status());
            }
            AppointmentRecord updated = existing.checkIn(checkedInBy, checkedInAt);
            appointmentsById.put(appointmentId, updated);
            return updated;
        }
    }

    @Override
    public AppointmentRecord transitionQueueStatus(
            UUID appointmentId,
            AppointmentStatus expectedStatus,
            AppointmentStatus newStatus,
            Instant updatedAt) {
        synchronized (bookingLock) {
            AppointmentRecord existing = appointmentsById.get(appointmentId);
            if (existing == null) {
                throw new AppointmentNotFoundException("Appointment not found: " + appointmentId);
            }
            if (existing.status() != expectedStatus) {
                throw new SlotConflictException(
                        "Expected appointment status " + expectedStatus + " but was " + existing.status());
            }
            AppointmentRecord updated = existing.withStatus(newStatus);
            if (newStatus == AppointmentStatus.REJECTED) {
                activeDoctorSlots.remove(new DoctorSlotKey(
                        existing.doctorId(), existing.appointmentDate(), existing.slotStart()));
                activePatientSlots.remove(new PatientSlotKey(
                        existing.patientId(), existing.appointmentDate(), existing.slotStart()));
            }
            appointmentsById.put(appointmentId, updated);
            return updated;
        }
    }

    @Override
    public List<AppointmentRecord> findForCheckIn(LocalDate date, UUID doctorId, String query) {
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase();
        return appointmentsById.values().stream()
                .filter(record -> record.appointmentDate().equals(date))
                .filter(record -> doctorId == null || record.doctorId().equals(doctorId))
                .filter(record -> normalizedQuery.isEmpty() || matchesQuery(record, normalizedQuery))
                .sorted(Comparator.comparing(AppointmentRecord::slotStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private boolean matchesQuery(AppointmentRecord record, String normalizedQuery) {
        return record.bookingReference().toLowerCase().contains(normalizedQuery)
                || record.id().toString().toLowerCase().contains(normalizedQuery)
                || record.patientId().toString().toLowerCase().contains(normalizedQuery);
    }

    @Override
    public List<BookedSlot> findBookedSlots(UUID doctorId, LocalDate date) {
        return appointmentsById.values().stream()
                .filter(record -> record.doctorId().equals(doctorId)
                        && record.appointmentDate().equals(date)
                        && record.slotStart() != null
                        && record.status() != AppointmentStatus.CANCELLED
                        && record.status() != AppointmentStatus.REJECTED)
                .map(record -> new BookedSlot(record.slotStart(), record.slotEnd()))
                .toList();
    }
}
