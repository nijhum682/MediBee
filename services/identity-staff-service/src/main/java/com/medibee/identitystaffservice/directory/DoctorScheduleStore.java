package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DoctorScheduleStore {
    DoctorScheduleSlot save(DoctorScheduleSlot slot);

    Optional<DoctorScheduleSlot> findById(UUID id);

    List<DoctorScheduleSlot> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(UUID doctorId);

    void deleteById(UUID id);
}
