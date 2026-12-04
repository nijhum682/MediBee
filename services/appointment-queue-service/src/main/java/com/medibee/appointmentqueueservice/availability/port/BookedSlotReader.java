package com.medibee.appointmentqueueservice.availability.port;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Port for reading non-cancelled booked intervals from appointment_db.
 */
public interface BookedSlotReader {

    List<BookedSlot> findBookedSlots(UUID doctorId, LocalDate date);
}
