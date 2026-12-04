package com.medibee.identitystaffservice.directory;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("local")
public class InMemoryDoctorScheduleStore implements DoctorScheduleStore {

    private final Map<UUID, DoctorScheduleSlot> slots = new ConcurrentHashMap<>();

    public InMemoryDoctorScheduleStore() {
        UUID activeDoctorId = UUID.nameUUIDFromBytes("doctor@medibee.local".getBytes());
        save(new DoctorScheduleSlot(
                UUID.nameUUIDFromBytes("slot:doctor-mon".getBytes()),
                activeDoctorId,
                DayOfWeek.MONDAY,
                LocalTime.of(9, 0),
                LocalTime.of(13, 0),
                20,
                12,
                "Room 204",
                true,
                Instant.now()));
        save(new DoctorScheduleSlot(
                UUID.nameUUIDFromBytes("slot:doctor-wed".getBytes()),
                activeDoctorId,
                DayOfWeek.WEDNESDAY,
                LocalTime.of(15, 0),
                LocalTime.of(19, 0),
                20,
                12,
                "Room 204",
                true,
                Instant.now()));
    }

    @Override
    public DoctorScheduleSlot save(DoctorScheduleSlot slot) {
        slots.put(slot.getId(), slot);
        return slot;
    }

    @Override
    public Optional<DoctorScheduleSlot> findById(UUID id) {
        return Optional.ofNullable(slots.get(id));
    }

    @Override
    public List<DoctorScheduleSlot> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(UUID doctorId) {
        return slots.values().stream()
                .filter(s -> s.getDoctorId().equals(doctorId))
                .sorted(Comparator.comparing(DoctorScheduleSlot::getDayOfWeek)
                        .thenComparing(DoctorScheduleSlot::getStartTime))
                .toList();
    }

    @Override
    public void deleteById(UUID id) {
        slots.remove(id);
    }
}
