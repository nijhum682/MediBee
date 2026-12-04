package com.medibee.appointmentqueueservice.repository;

import com.medibee.appointmentqueueservice.domain.AppointmentEntity;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for appointment_db.
 */
public interface AppointmentRepository extends JpaRepository<AppointmentEntity, UUID> {

    List<AppointmentEntity> findByDoctorIdAndAppointmentDateAndStatusNot(
            UUID doctorId,
            LocalDate appointmentDate,
            AppointmentStatus excludedStatus);

    List<AppointmentEntity> findByPatientIdOrderByAppointmentDateDescSlotStartDesc(UUID patientId);

    List<AppointmentEntity> findByAppointmentDateOrderBySlotStartAsc(LocalDate appointmentDate);

    List<AppointmentEntity> findByDoctorIdAndAppointmentDateOrderBySlotStartAsc(
            UUID doctorId, LocalDate appointmentDate);

    boolean existsByPatientIdAndAppointmentDateAndSlotStartAndStatusNot(
            UUID patientId,
            LocalDate appointmentDate,
            LocalTime slotStart,
            AppointmentStatus excludedStatus);
}
