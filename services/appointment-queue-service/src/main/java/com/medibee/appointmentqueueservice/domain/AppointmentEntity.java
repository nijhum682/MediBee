package com.medibee.appointmentqueueservice.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * JPA entity backed by the appointments table in appointment_db.
 * Cross-service doctor and patient references are stored strictly as UUIDs.
 */
@Entity
@Table(name = "appointments")
public class AppointmentEntity {

    @Id
    private UUID id;

    @Column(name = "booking_reference", nullable = false, length = 32)
    private String bookingReference;

    @Column(name = "doctor_id", nullable = false)
    private UUID doctorId;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate appointmentDate;

    @Column(name = "slot_start")
    private LocalTime slotStart;

    @Column(name = "slot_end")
    private LocalTime slotEnd;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AppointmentStatus status;

    @Column(name = "reason", length = 250)
    private String reason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 250)
    private String cancellationReason;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    @Column(name = "checked_in_by")
    private UUID checkedInBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AppointmentEntity() {
    }

    public AppointmentEntity(
            UUID id,
            String bookingReference,
            UUID doctorId,
            UUID patientId,
            LocalDate appointmentDate,
            LocalTime slotStart,
            LocalTime slotEnd,
            String timeZone,
            AppointmentStatus status,
            String reason,
            Instant now) {
        this.id = id;
        this.bookingReference = bookingReference;
        this.doctorId = doctorId;
        this.patientId = patientId;
        this.appointmentDate = appointmentDate;
        this.slotStart = slotStart;
        this.slotEnd = slotEnd;
        this.timeZone = timeZone;
        this.status = status;
        this.reason = reason;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markCancelled(String cancellationReason, Instant now) {
        this.status = AppointmentStatus.CANCELLED;
        this.cancellationReason = cancellationReason;
        this.cancelledAt = now;
        this.updatedAt = now;
    }

    public void markCheckedIn(UUID checkedInBy, Instant now) {
        this.status = AppointmentStatus.CHECKED_IN;
        this.checkedInBy = checkedInBy;
        this.checkedInAt = now;
        this.updatedAt = now;
    }

    public void assignSlot(LocalTime start, LocalTime end, Instant now) {
        this.slotStart = start;
        this.slotEnd = end;
        updateStatus(AppointmentStatus.ACCEPTED, now);
    }

    public void updateStatus(AppointmentStatus newStatus, Instant now) {
        this.status = newStatus;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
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

    public LocalDate getAppointmentDate() {
        return appointmentDate;
    }

    public LocalTime getSlotStart() {
        return slotStart;
    }

    public LocalTime getSlotEnd() {
        return slotEnd;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public Instant getCheckedInAt() {
        return checkedInAt;
    }

    public UUID getCheckedInBy() {
        return checkedInBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
