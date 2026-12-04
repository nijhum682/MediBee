package com.medibee.appointmentqueueservice.repository;

import com.medibee.appointmentqueueservice.domain.QueueSessionEntity;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for queue_sessions in appointment_db.
 */
public interface QueueSessionRepository extends JpaRepository<QueueSessionEntity, UUID> {

    Optional<QueueSessionEntity> findByDoctorIdAndSessionDate(UUID doctorId, LocalDate sessionDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM QueueSessionEntity s WHERE s.id = :id")
    Optional<QueueSessionEntity> findByIdForUpdate(@Param("id") UUID id);
}
