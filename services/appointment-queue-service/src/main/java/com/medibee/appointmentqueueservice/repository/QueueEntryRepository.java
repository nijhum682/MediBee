package com.medibee.appointmentqueueservice.repository;

import com.medibee.appointmentqueueservice.domain.QueueEntryEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for queue_entries in appointment_db.
 */
public interface QueueEntryRepository extends JpaRepository<QueueEntryEntity, UUID> {

    List<QueueEntryEntity> findBySessionIdOrderBySerialNumberAsc(UUID sessionId);

    Optional<QueueEntryEntity> findByAppointmentId(UUID appointmentId);
}
