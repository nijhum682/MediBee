package com.medibee.appointmentqueueservice.availability.model;

import java.time.OffsetDateTime;

/**
 * API representation of a single bookable or non-selectable appointment slot.
 */
public record TimeSlotDto(
        String startTime,
        String endTime,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        SlotStatus status,
        boolean selectable) {
}
