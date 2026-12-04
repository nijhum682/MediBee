package com.medibee.appointmentqueueservice.availability.adapter;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import com.medibee.appointmentqueueservice.availability.port.BookedSlotReader;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import com.medibee.appointmentqueueservice.repository.AppointmentRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * PostgreSQL/JPA implementation of BookedSlotReader backed by appointment_db.
 */
@Component
@Profile("!local")
public class JpaBookedSlotReader implements BookedSlotReader {

    private final AppointmentRepository appointmentRepository;

    public JpaBookedSlotReader(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Override
    public List<BookedSlot> findBookedSlots(UUID doctorId, LocalDate date) {
        return appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusNotIn(doctorId, date,
                        List.of(AppointmentStatus.CANCELLED, AppointmentStatus.REJECTED))
                .stream()
                .filter(entity -> entity.getSlotStart() != null)
                .map(entity -> new BookedSlot(entity.getSlotStart(), entity.getSlotEnd()))
                .toList();
    }
}
