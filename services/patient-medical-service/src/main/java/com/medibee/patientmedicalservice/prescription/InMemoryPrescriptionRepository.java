package com.medibee.patientmedicalservice.prescription;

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
public class InMemoryPrescriptionRepository implements PrescriptionRepository {

    private final Map<UUID, Prescription> byId = new ConcurrentHashMap<>();

    @Override
    public Optional<Prescription> findById(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Optional<Prescription> findByAppointmentId(UUID appointmentId) {
        return byId.values().stream()
                .filter(p -> appointmentId.equals(p.getAppointmentId()))
                .findFirst();
    }

    @Override
    public List<Prescription> findByPatientIdentityId(UUID patientIdentityId) {
        return byId.values().stream()
                .filter(p -> patientIdentityId.equals(p.getPatientIdentityId()))
                .sorted(Comparator.comparing(Prescription::getIssuedAt).reversed())
                .toList();
    }

    @Override
    public Prescription save(Prescription prescription) {
        byId.put(prescription.getId(), prescription);
        return prescription;
    }
}
