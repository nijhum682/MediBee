package com.medibee.appointmentqueueservice.repository;

import com.medibee.appointmentqueueservice.domain.AppointmentEntity;
import com.medibee.appointmentqueueservice.domain.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for appointment_db.
 */
public interface AppointmentRepository extends JpaRepository<AppointmentEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AppointmentEntity a where a.id = :id")
    Optional<AppointmentEntity> findByIdForUpdate(@Param("id") UUID id);

    List<AppointmentEntity> findByDoctorIdAndAppointmentDateAndStatusNotIn(
            UUID doctorId,
            LocalDate appointmentDate,
            List<AppointmentStatus> excludedStatuses);

    List<AppointmentEntity> findByPatientIdOrderByAppointmentDateDescSlotStartDesc(UUID patientId);

    List<AppointmentEntity> findByAppointmentDateOrderBySlotStartAsc(LocalDate appointmentDate);

    List<AppointmentEntity> findByDoctorIdAndAppointmentDateOrderBySlotStartAsc(
            UUID doctorId, LocalDate appointmentDate);

    boolean existsByPatientIdAndAppointmentDateAndSlotStartAndStatusNotIn(
            UUID patientId,
            LocalDate appointmentDate,
            LocalTime slotStart,
            List<AppointmentStatus> excludedStatuses);
}
