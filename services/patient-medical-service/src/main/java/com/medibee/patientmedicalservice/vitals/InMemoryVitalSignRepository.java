package com.medibee.patientmedicalservice.vitals;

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
public class InMemoryVitalSignRepository implements VitalSignRepository {

    private final Map<UUID, VitalSign> byAppointmentId = new ConcurrentHashMap<>();

    @Override
    public Optional<VitalSign> findByAppointmentId(UUID appointmentId) {
        return Optional.ofNullable(byAppointmentId.get(appointmentId));
    }

    @Override
    public List<VitalSign> findByPatientIdentityId(UUID patientIdentityId) {
        return byAppointmentId.values().stream()
                .filter(v -> patientIdentityId.equals(v.getPatientIdentityId()))
                .sorted(Comparator.comparing(VitalSign::getRecordedAt).reversed())
                .toList();
    }

    @Override
    public VitalSign save(VitalSign vitalSign) {
        byAppointmentId.put(vitalSign.getAppointmentId(), vitalSign);
        return vitalSign;
    }
}
