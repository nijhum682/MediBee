package com.medibee.appointmentqueueservice.queue.model;

import com.medibee.appointmentqueueservice.checkin.model.CheckInAppointmentDto;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Complete queue board payload for doctor and assistant queue controls.
 */
public record QueueBoardResponse(
        UUID sessionId,
        UUID doctorId,
        String doctorName,
        String department,
        LocalDate date,
        boolean sessionExists,
        String sessionStatus,
        int nextSerial,
        QueueEntryDto nowServing,
        List<QueueEntryDto> entries,
        List<CheckInAppointmentDto> readyForSerial,
        List<QueueEventDto> events) {
}
