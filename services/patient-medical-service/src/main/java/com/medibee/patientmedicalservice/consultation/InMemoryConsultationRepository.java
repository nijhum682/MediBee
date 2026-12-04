package com.medibee.patientmedicalservice.consultation;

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
public class InMemoryConsultationRepository implements ConsultationRepository {

    private final Map<UUID, ConsultationRecord> byAppointmentId = new ConcurrentHashMap<>();

    @Override
    public Optional<ConsultationRecord> findByAppointmentId(UUID appointmentId) {
        return Optional.ofNullable(byAppointmentId.get(appointmentId));
    }

    @Override
    public List<ConsultationRecord> findByPatientIdentityId(UUID patientIdentityId) {
        return byAppointmentId.values().stream()
                .filter(c -> patientIdentityId.equals(c.getPatientIdentityId()))
                .sorted(Comparator.comparing(ConsultationRecord::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public List<ConsultationRecord> findByDoctorIdentityId(UUID doctorIdentityId) {
        return byAppointmentId.values().stream()
                .filter(c -> doctorIdentityId.equals(c.getDoctorIdentityId()))
                .sorted(Comparator.comparing(ConsultationRecord::getUpdatedAt).reversed())
                .toList();
    }

    @Override
    public ConsultationRecord save(ConsultationRecord record) {
        byAppointmentId.put(record.getAppointmentId(), record);
        return record;
    }
}
