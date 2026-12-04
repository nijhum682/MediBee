package com.medibee.appointmentqueueservice.repository;

import com.medibee.appointmentqueueservice.domain.QueueEventEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for auditable queue_events in appointment_db.
 */
public interface QueueEventRepository extends JpaRepository<QueueEventEntity, UUID> {

    List<QueueEventEntity> findBySessionIdOrderByOccurredAtDesc(UUID sessionId);
}
