package com.medibee.appointmentqueueservice.booking.adapter;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.booking.model.AppointmentRecord;
import com.medibee.appointmentqueueservice.booking.port.AppointmentStore;
import com.medibee.appointmentqueueservice.booking.service.AppointmentNotFoundException;
import com.medibee.appointmentqueueservice.booking.service.SlotConflictException;
import com.medibee.appointmentqueueservice.domain.AppointmentEntity;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.repository.AppointmentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL/JPA implementation of AppointmentStore backed by appointment_db.
 */
@Component
@Profile("!local")
public class JpaAppointmentStore implements AppointmentStore {

    private final AppointmentRepository appointmentRepository;
    private final DoctorScheduleClient scheduleClient;

    public JpaAppointmentStore(AppointmentRepository appointmentRepository, DoctorScheduleClient scheduleClient) {
        this.appointmentRepository = appointmentRepository;
        this.scheduleClient = scheduleClient;
    }

    @Override
    @Transactional
    public AppointmentRecord createBooking(AppointmentRecord candidate) {
        if (candidate.slotStart() != null && appointmentRepository.existsByPatientIdAndAppointmentDateAndSlotStartAndStatusNotIn(
                candidate.patientId(),
                candidate.appointmentDate(),
                candidate.slotStart(),
                List.of(AppointmentStatus.CANCELLED, AppointmentStatus.REJECTED))) {
            throw new SlotConflictException("You already have an active appointment at this time");
        }

        var entity = new AppointmentEntity(
                candidate.id(),
                candidate.bookingReference(),
                candidate.doctorId(),
                candidate.patientId(),
                candidate.appointmentDate(),
                candidate.slotStart(),
                candidate.slotEnd(),
                candidate.timeZone(),
                candidate.status(),
                candidate.reason(),
                candidate.createdAt());

        try {
            AppointmentEntity saved = appointmentRepository.saveAndFlush(entity);
            return toRecord(saved, candidate.doctorName(), candidate.department());
        } catch (DataIntegrityViolationException ex) {
            throw new SlotConflictException("Selected time slot is already booked");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppointmentRecord> findById(UUID appointmentId) {
        return appointmentRepository.findById(appointmentId)
                .map(entity -> {
                    DoctorInfo doctorInfo = resolveDoctorInfo(entity.getDoctorId());
                    return toRecord(entity, doctorInfo.name(), doctorInfo.department());
                });
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentRecord> findByPatientId(UUID patientId) {
        return appointmentRepository.findByPatientIdOrderByAppointmentDateDescSlotStartDesc(patientId)
                .stream()
                .map(entity -> {
                    DoctorInfo doctorInfo = resolveDoctorInfo(entity.getDoctorId());
                    return toRecord(entity, doctorInfo.name(), doctorInfo.department());
                })
                .toList();
    }

    @Override
    @Transactional
    public AppointmentRecord saveCancellation(UUID appointmentId, String cancellationReason, Instant cancelledAt) {
        AppointmentEntity entity = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        if (entity.getStatus() != AppointmentStatus.BOOKED && entity.getStatus() != AppointmentStatus.ACCEPTED) {
            throw new SlotConflictException("Appointment can no longer be cancelled");
        }
        entity.markCancelled(cancellationReason, cancelledAt);
        AppointmentEntity saved = appointmentRepository.saveAndFlush(entity);
        DoctorInfo doctorInfo = resolveDoctorInfo(saved.getDoctorId());
        return toRecord(saved, doctorInfo.name(), doctorInfo.department());
    }

    @Override
    @Transactional
    public AppointmentRecord assignRequestedSlot(UUID id, LocalTime start, LocalTime end, Instant now) {
        AppointmentEntity request = appointmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + id));
        if (request.getStatus() != AppointmentStatus.BOOKED) {
            throw new SlotConflictException("Request already has a decision");
        }
        if (!start.equals(request.getSlotStart())
                && appointmentRepository.existsByPatientIdAndAppointmentDateAndSlotStartAndStatusNotIn(
                request.getPatientId(), request.getAppointmentDate(), start,
                List.of(AppointmentStatus.CANCELLED, AppointmentStatus.REJECTED))) {
            throw new SlotConflictException("Patient already has an appointment at this time");
        }
        request.assignSlot(start, end, now);
        try {
            appointmentRepository.saveAndFlush(request);
        } catch (DataIntegrityViolationException ex) {
            throw new SlotConflictException("Selected time slot is already booked");
        }
        DoctorInfo doctor = resolveDoctorInfo(request.getDoctorId());
        return toRecord(request, doctor.name(), doctor.department());
    }

    @Override
    @Transactional
    public AppointmentRecord saveCheckIn(UUID appointmentId, UUID checkedInBy, Instant checkedInAt) {
        AppointmentEntity entity = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        if (entity.getStatus() == AppointmentStatus.CHECKED_IN) {
            throw new SlotConflictException("Appointment is already checked in");
        }
        if (entity.getStatus() != AppointmentStatus.ACCEPTED) {
            throw new SlotConflictException(
                    "Cannot check in appointment with status " + entity.getStatus());
        }
        entity.markCheckedIn(checkedInBy, checkedInAt);
        AppointmentEntity saved = appointmentRepository.saveAndFlush(entity);
        DoctorInfo doctorInfo = resolveDoctorInfo(saved.getDoctorId());
        return toRecord(saved, doctorInfo.name(), doctorInfo.department());
    }

    @Override
    @Transactional
    public AppointmentRecord transitionQueueStatus(
            UUID appointmentId,
            AppointmentStatus expectedStatus,
            AppointmentStatus newStatus,
            Instant updatedAt) {
        AppointmentEntity entity = appointmentRepository.findByIdForUpdate(appointmentId)
                .orElseThrow(() -> new AppointmentNotFoundException("Appointment not found: " + appointmentId));
        if (entity.getStatus() != expectedStatus) {
            throw new SlotConflictException(
                    "Expected appointment status " + expectedStatus + " but was " + entity.getStatus());
        }
        entity.updateStatus(newStatus, updatedAt);
        AppointmentEntity saved = appointmentRepository.saveAndFlush(entity);
        DoctorInfo doctorInfo = resolveDoctorInfo(saved.getDoctorId());
        return toRecord(saved, doctorInfo.name(), doctorInfo.department());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentRecord> findForCheckIn(LocalDate date, UUID doctorId, String query) {
        List<AppointmentEntity> rows = doctorId != null
                ? appointmentRepository.findByDoctorIdAndAppointmentDateOrderBySlotStartAsc(doctorId, date)
                : appointmentRepository.findByAppointmentDateOrderBySlotStartAsc(date);
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase();
        return rows.stream()
                .filter(entity -> normalizedQuery.isEmpty() || matchesQuery(entity, normalizedQuery))
                .map(entity -> {
                    DoctorInfo doctorInfo = resolveDoctorInfo(entity.getDoctorId());
                    return toRecord(entity, doctorInfo.name(), doctorInfo.department());
                })
                .toList();
    }

    private boolean matchesQuery(AppointmentEntity entity, String normalizedQuery) {
        return entity.getBookingReference().toLowerCase().contains(normalizedQuery)
                || entity.getId().toString().toLowerCase().contains(normalizedQuery)
                || entity.getPatientId().toString().toLowerCase().contains(normalizedQuery);
    }

    private DoctorInfo resolveDoctorInfo(UUID doctorId) {
        try {
            Optional<DoctorScheduleSnapshot> snapshot = scheduleClient.fetchDoctorSchedule(doctorId);
            if (snapshot.isPresent()) {
                return new DoctorInfo(snapshot.get().doctorName(), snapshot.get().department());
            }
        } catch (RuntimeException ignored) {
        }
        return new DoctorInfo("Doctor (" + doctorId.toString().substring(0, 8) + ")", "General");
    }

    private AppointmentRecord toRecord(AppointmentEntity entity, String doctorName, String department) {
        return new AppointmentRecord(
                entity.getId(),
                entity.getBookingReference(),
                entity.getDoctorId(),
                doctorName,
                department,
                entity.getPatientId(),
                entity.getAppointmentDate(),
                entity.getSlotStart(),
                entity.getSlotEnd(),
                entity.getTimeZone(),
                entity.getStatus(),
                entity.getReason(),
                entity.getCancellationReason(),
                entity.getCreatedAt(),
                entity.getCancelledAt(),
                entity.getCheckedInAt(),
                entity.getCheckedInBy());
    }

    private record DoctorInfo(String name, String department) {
    }
}
