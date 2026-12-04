package com.medibee.identitystaffservice.directory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("postgres")
public class JpaDoctorScheduleStore implements DoctorScheduleStore {

    private final DoctorScheduleJpaRepository repository;

    public JpaDoctorScheduleStore(DoctorScheduleJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public DoctorScheduleSlot save(DoctorScheduleSlot slot) {
        return repository.save(slot);
    }

    @Override
    public Optional<DoctorScheduleSlot> findById(UUID id) {
        return repository.findById(id);
    }

    @Override
    public List<DoctorScheduleSlot> findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(UUID doctorId) {
        return repository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId);
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }
}
