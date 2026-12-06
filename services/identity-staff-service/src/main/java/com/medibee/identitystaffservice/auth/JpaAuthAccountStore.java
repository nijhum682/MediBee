package com.medibee.identitystaffservice.auth;

import com.medibee.identitystaffservice.patient.PatientAccount;
import com.medibee.identitystaffservice.patient.PatientAccountJpaRepository;
import com.medibee.identitystaffservice.staff.StaffAccount;
import com.medibee.identitystaffservice.staff.StaffAccountStore;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!local")
public class JpaAuthAccountStore implements AuthAccountStore {

    private final AuthAccountJpaRepository repository;
    private final PatientAccountJpaRepository patientRepository;
    private final StaffAccountStore staffRepository;

    public JpaAuthAccountStore(
            AuthAccountJpaRepository repository,
            PatientAccountJpaRepository patientRepository,
            StaffAccountStore staffRepository) {
        this.repository = repository;
        this.patientRepository = patientRepository;
        this.staffRepository = staffRepository;
    }

    @Override
    public Optional<AuthAccount> findByEmailIgnoreCase(String email) {
        return repository.findByEmailIgnoreCase(email)
                .or(() -> patientRepository.findByEmailIgnoreCase(email).map(JpaAuthAccountStore::fromPatient))
                .or(() -> staffRepository.findByEmailIgnoreCase(email).map(JpaAuthAccountStore::fromStaff));
    }

    @Override
    public Optional<AuthAccount> findById(UUID id) {
        return repository.findById(id)
                .or(() -> patientRepository.findById(id).map(JpaAuthAccountStore::fromPatient))
                .or(() -> staffRepository.findById(id).map(JpaAuthAccountStore::fromStaff));
    }

    @Override
    public AuthAccount save(AuthAccount account) {
        return repository.save(account);
    }

    private static AuthAccount fromPatient(PatientAccount patient) {
        return new AuthAccount(
                patient.getId(),
                patient.getFullName(),
                patient.getEmail(),
                patient.getPhone(),
                patient.getPasswordHash(),
                AuthRole.valueOf(patient.getRole()),
                AuthStatus.valueOf(patient.getStatus()),
                patient.getCreatedAt());
    }

    private static AuthAccount fromStaff(StaffAccount staff) {
        return new AuthAccount(
                staff.getId(),
                staff.getFullName(),
                staff.getEmail(),
                staff.getPhone(),
                staff.getPasswordHash(),
                AuthRole.valueOf(staff.getRole().name()),
                AuthStatus.valueOf(staff.getStatus().name()),
                staff.getCreatedAt());
    }
}
