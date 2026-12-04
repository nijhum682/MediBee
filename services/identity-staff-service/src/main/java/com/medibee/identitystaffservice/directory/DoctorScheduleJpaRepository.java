package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorScheduleJpaRepository extends JpaRepository<DoctorScheduleSlot, UUID> {
    List<DoctorScheduleSlot> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(UUID doctorId);
}
