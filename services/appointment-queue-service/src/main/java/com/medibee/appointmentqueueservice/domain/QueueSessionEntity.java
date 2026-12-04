package com.medibee.appointmentqueueservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA entity backed by queue_sessions in appointment_db.
 */
@Entity
@Table(name = "queue_sessions")
public class QueueSessionEntity {

    @Id
    private UUID id;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private QueueSessionStatus status;

    @Column(name = "next_serial", nullable = false)
    private int nextSerial;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QueueSessionEntity() {
    }

    public QueueSessionEntity(
            UUID id,
            UUID doctorId,
            LocalDate sessionDate,
            QueueSessionStatus status,
            int nextSerial,
            UUID createdBy,
            Instant now) {
        this.id = id;
        this.doctorId = doctorId;
        this.sessionDate = sessionDate;
        this.status = status;
        this.nextSerial = nextSerial;
        this.createdBy = createdBy;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public int allocateSerial(Instant now) {
        int issued = this.nextSerial;
        this.nextSerial = issued + 1;
        this.updatedAt = now;
        return issued;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public LocalDate getSessionDate() {
        return sessionDate;
    }

    public QueueSessionStatus getStatus() {
        return status;
    }

    public int getNextSerial() {
        return nextSerial;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
