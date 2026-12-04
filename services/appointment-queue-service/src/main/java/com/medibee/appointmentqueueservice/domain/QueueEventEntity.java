package com.medibee.appointmentqueueservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * JPA entity backed by queue_events in appointment_db for auditable queue transitions.
 */
@Entity
@Table(name = "queue_events")
public class QueueEventEntity {

    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "entry_id")
    private UUID entryId;

    @Column(name = "appointment_id")
    private UUID appointmentId;

    @Column(name = "serial_number")
    private Integer serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 32)
    private QueueEventType eventType;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(name = "actor_role", nullable = false, length = 24)
    private String actorRole;

    @Column(name = "details", length = 250)
    private String details;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected QueueEventEntity() {
    }

    public QueueEventEntity(
            UUID id,
            UUID sessionId,
            UUID entryId,
            UUID appointmentId,
            Integer serialNumber,
            QueueEventType eventType,
            UUID actorId,
            String actorRole,
            String details,
            Instant occurredAt) {
        this.id = id;
        this.sessionId = sessionId;
        this.entryId = entryId;
        this.appointmentId = appointmentId;
        this.serialNumber = serialNumber;
        this.eventType = eventType;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.details = details;
        this.occurredAt = occurredAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getEntryId() {
        return entryId;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public Integer getSerialNumber() {
        return serialNumber;
    }

    public QueueEventType getEventType() {
        return eventType;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorRole() {
        return actorRole;
    }

    public String getDetails() {
        return details;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
