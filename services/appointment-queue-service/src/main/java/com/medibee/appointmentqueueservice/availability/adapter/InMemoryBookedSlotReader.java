package com.medibee.appointmentqueueservice.availability.adapter;

import com.medibee.appointmentqueueservice.availability.model.BookedSlot;
import com.medibee.appointmentqueueservice.availability.port.BookedSlotReader;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * In-memory BookedSlotReader used when the local profile disables database auto-configuration.
 */
@Component
@Profile("local")
public class InMemoryBookedSlotReader implements BookedSlotReader {

    private record Key(UUID doctorId, LocalDate date) {
    }

    private final Map<Key, List<BookedSlot>> bookings = new ConcurrentHashMap<>();

    public InMemoryBookedSlotReader(AppointmentProperties properties, Clock hospitalClock) {
        if (properties.isLocalDemoData()) {
            LocalDate today = LocalDate.now(hospitalClock);
            LocalDate tomorrow = today.plusDays(1);
            addBookedSlot(LocalDemoScheduleCatalog.DR_RAHMAN_ID, today,
                    new BookedSlot(LocalTime.of(9, 30), LocalTime.of(9, 45)));
            addBookedSlot(LocalDemoScheduleCatalog.DR_RAHMAN_ID, tomorrow,
                    new BookedSlot(LocalTime.of(10, 0), LocalTime.of(10, 15)));
            addBookedSlot(LocalDemoScheduleCatalog.DR_KARIM_ID, today,
                    new BookedSlot(LocalTime.of(14, 40), LocalTime.of(15, 0)));
        }
    }

    public void addBookedSlot(UUID doctorId, LocalDate date, BookedSlot slot) {
        bookings.computeIfAbsent(new Key(doctorId, date), ignored -> new CopyOnWriteArrayList<>()).add(slot);
    }

    @Override
    public List<BookedSlot> findBookedSlots(UUID doctorId, LocalDate date) {
        return List.copyOf(bookings.getOrDefault(new Key(doctorId, date), List.of()));
    }
}
