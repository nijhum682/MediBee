package com.medibee.appointmentqueueservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA entity backed by queue_entries in appointment_db.
 */
@Entity
@Table(name = "queue_entries")
public class QueueEntryEntity {

    @Id
    private UUID id;

    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "appointment_id", nullable = false, unique = true)
    private UUID appointmentId;

    @Column(name = "booking_reference", nullable = false, length = 32)
    private String bookingReference;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "slot_start", nullable = false)
    private LocalTime slotStart;

    @Column(name = "slot_end", nullable = false)
    private LocalTime slotEnd;

    @Column(name = "serial_number", nullable = false)
    private int serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private QueueEntryStatus status;

    @Column(name = "called_at")
    private Instant calledAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected QueueEntryEntity() {
    }

    public QueueEntryEntity(
            UUID id,
            UUID sessionId,
            UUID appointmentId,
            String bookingReference,
            UUID doctorId,
            UUID patientId,
            LocalTime slotStart,
            LocalTime slotEnd,
            int serialNumber,
            Instant now) {
        this.id = id;
        this.sessionId = sessionId;
        this.appointmentId = appointmentId;
        this.bookingReference = bookingReference;
        this.doctorId = doctorId;
        this.patientId = patientId;
        this.slotStart = slotStart;
        this.slotEnd = slotEnd;
        this.serialNumber = serialNumber;
        this.status = QueueEntryStatus.WAITING;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markServing(Instant now) {
        this.status = QueueEntryStatus.SERVING;
        this.calledAt = now;
        this.updatedAt = now;
    }

    public void markSkipped(Instant now) {
        this.status = QueueEntryStatus.SKIPPED;
        this.updatedAt = now;
    }

    public void markCompleted(Instant now) {
        this.status = QueueEntryStatus.COMPLETED;
        this.completedAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public UUID getAppointmentId() {
        return appointmentId;
    }

    public String getBookingReference() {
        return bookingReference;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getPatientId() {
        return patientId;
    }

    public LocalTime getSlotStart() {
        return slotStart;
    }

    public LocalTime getSlotEnd() {
        return slotEnd;
    }

    public int getSerialNumber() {
        return serialNumber;
    }

    public QueueEntryStatus getStatus() {
        return status;
    }

    public Instant getCalledAt() {
        return calledAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
