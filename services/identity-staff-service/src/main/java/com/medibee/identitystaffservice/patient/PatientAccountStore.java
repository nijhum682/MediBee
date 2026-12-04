package com.medibee.identitystaffservice.patient;

public interface PatientAccountStore {

    boolean existsByEmailIgnoreCase(String email);

    PatientAccount save(PatientAccount account);
}
