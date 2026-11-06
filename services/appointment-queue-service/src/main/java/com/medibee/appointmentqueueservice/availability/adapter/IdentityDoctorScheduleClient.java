package com.medibee.appointmentqueueservice.availability.adapter;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.port.DoctorScheduleClient;
import com.medibee.appointmentqueueservice.availability.service.IdentityServiceUnavailableException;
import com.medibee.appointmentqueueservice.config.AppointmentProperties;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.time.DayOfWeek;
import java.time.LocalTime;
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

    private record DirectoryDoctor(UUID id, String fullName, String departmentName,
            List<DirectorySlot> schedules) {
    }

    private record DirectorySlot(DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime,
            Integer slotDurationMinutes, boolean active) {
    }

    private final RestClient identityRestClient;
    private final AppointmentProperties properties;

    public IdentityDoctorScheduleClient(RestClient identityRestClient, AppointmentProperties properties) {
        this.identityRestClient = identityRestClient;
        this.properties = properties;
    }

    @Override
    public Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId) {
        try {
            DirectoryDoctor doctor = identityRestClient.get()
                    .uri("/api/v1/identity/doctors/{doctorId}", doctorId)
                    .retrieve()
                    .body(DirectoryDoctor.class);
            if (doctor == null) {
                return Optional.empty();
            }
            List<ScheduleWindow> windows = activeSlots(doctor).stream()
                    .map(slot -> new ScheduleWindow(slot.dayOfWeek(), slot.startTime(),
                            slot.endTime(), slot.slotDurationMinutes()))
                    .toList();
            return Optional.of(new DoctorScheduleSnapshot(doctor.id(), doctor.fullName(),
                    doctor.departmentName(), true, true, properties.getDefaultSlotMinutes(), windows));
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
            DirectoryDoctor[] doctors = identityRestClient.get()
                    .uri("/api/v1/identity/doctors")
                    .retrieve()
                    .body(DirectoryDoctor[].class);
            if (doctors == null) {
                return List.of();
            }
            return Arrays.stream(doctors)
                    .filter(doctor -> !activeSlots(doctor).isEmpty())
                    .map(doctor -> new SchedulableDoctorDto(doctor.id(), doctor.fullName(),
                            doctor.departmentName(), true, properties.getDefaultSlotMinutes()))
                    .toList();
        } catch (RestClientException ex) {
            if (properties.isLocalDemoData()) {
                return LocalDemoScheduleCatalog.listActive();
            }
            throw new IdentityServiceUnavailableException("Identity service is currently unavailable", ex);
        }
    }
    private List<DirectorySlot> activeSlots(DirectoryDoctor doctor) {
        return doctor.schedules() == null ? List.of() : doctor.schedules().stream()
                .filter(DirectorySlot::active)
                .toList();
    }
}
