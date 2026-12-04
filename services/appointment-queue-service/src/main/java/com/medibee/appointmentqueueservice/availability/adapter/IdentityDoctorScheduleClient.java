package com.medibee.appointmentqueueservice.availability.adapter;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.IdentityServiceUnavailableException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * HTTP client adapter calling identity-staff-service for doctor schedules and active status.
 */
@Component
public class IdentityDoctorScheduleClient implements DoctorScheduleClient {

    private final RestClient identityRestClient;
    private final AppointmentProperties properties;

    public IdentityDoctorScheduleClient(RestClient identityRestClient, AppointmentProperties properties) {
        this.identityRestClient = identityRestClient;
        this.properties = properties;
    }

    @Override
    public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
        try {
            DoctorScheduleSnapshot snapshot = identityRestClient.get()
                    .uri("/api/v1/identity/doctors/{doctorId}/schedule", doctorId)
                    .retrieve()
                    .body(DoctorScheduleSnapshot.class);
            return Optional.ofNullable(snapshot);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                return properties.isLocalDemoData() ? LocalDemoScheduleCatalog.find(doctorId) : Optional.empty();
            }
            if (properties.isLocalDemoData()) {
                return LocalDemoScheduleCatalog.find(doctorId);
            }
            throw new IdentityServiceUnavailableException("Failed to fetch doctor schedule from identity service", ex);
        } catch (RestClientException ex) {
            if (properties.isLocalDemoData()) {
                return LocalDemoScheduleCatalog.find(doctorId);
            }
            throw new IdentityServiceUnavailableException("Identity service is currently unavailable", ex);
        }
    }

    @Override
    public List<SchedulableDoctorDto> listSchedulableDoctors() {
        try {
            SchedulableDoctorDto[] doctors = identityRestClient.get()
                    .uri("/api/v1/identity/doctors")
                    .retrieve()
                    .body(SchedulableDoctorDto[].class);
            if (doctors == null) {
                return List.of();
            }
            return Arrays.stream(doctors)
                    .filter(SchedulableDoctorDto::active)
                    .toList();
        } catch (RestClientException ex) {
            if (properties.isLocalDemoData()) {
                return LocalDemoScheduleCatalog.listActive();
            }
            throw new IdentityServiceUnavailableException("Identity service is currently unavailable", ex);
        }
    }
}
