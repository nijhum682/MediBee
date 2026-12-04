package com.medibee.appointmentqueueservice.availability.port;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port for retrieving doctor active/approval status and published schedules from identity-staff-service.
 */
public interface DoctorScheduleClient {

    Optional<DoctorScheduleSnapshot> fetchDoctorSchedule(UUID doctorId);

    List<SchedulableDoctorDto> listSchedulableDoctors();
}
