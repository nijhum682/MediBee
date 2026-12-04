package com.medibee.appointmentqueueservice.availability.model;

import java.util.List;
import java.util.UUID;

/**
 * Doctor status and published schedule retrieved from identity-staff-service.
 */
public record DoctorScheduleSnapshot(
        UUID doctorId,
        String doctorName,
        String department,
        boolean approved,
        boolean active,
        Integer slotDurationMinutes,
        List<ScheduleWindow> windows) {

    public boolean isEligibleForBooking() {
        return approved && active;
    }
}
