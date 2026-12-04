package com.medibee.appointmentqueueservice.availability.adapter;

import com.medibee.appointmentqueueservice.availability.model.DoctorScheduleSnapshot;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fictional local-only demo schedules used when running the database-free local profile
 * before identity-staff-service schedule endpoints are implemented.
 */
final class LocalDemoScheduleCatalog {

    static final UUID DR_RAHMAN_ID = UUID.fromString("11111111-1111-4111-8111-111111111101");
    static final UUID DR_KARIM_ID = UUID.fromString("11111111-1111-4111-8111-111111111102");
    static final UUID DR_INACTIVE_ID = UUID.fromString("11111111-1111-4111-8111-111111111109");

    private static final Map<UUID, DoctorScheduleSnapshot> DEMO_DOCTORS = Map.of(
            DR_RAHMAN_ID, new DoctorScheduleSnapshot(
                    DR_RAHMAN_ID,
                    "Dr. Amina Rahman (Demo)",
                    "Cardiology",
                    true,
                    true,
                    15,
                    allWeekWindows(LocalTime.of(9, 0), LocalTime.of(12, 0), 15)),
            DR_KARIM_ID, new DoctorScheduleSnapshot(
                    DR_KARIM_ID,
                    "Dr. Tariq Karim (Demo)",
                    "Neurology",
                    true,
                    true,
                    20,
                    allWeekWindows(LocalTime.of(14, 0), LocalTime.of(17, 0), 20)),
            DR_INACTIVE_ID, new DoctorScheduleSnapshot(
                    DR_INACTIVE_ID,
                    "Dr. Pending Staff (Demo)",
                    "Pediatrics",
                    false,
                    false,
                    15,
                    allWeekWindows(LocalTime.of(10, 0), LocalTime.of(12, 0), 15)));

    private LocalDemoScheduleCatalog() {
    }

    static Optional<DoctorScheduleSnapshot> find(UUID doctorId) {
        return Optional.ofNullable(DEMO_DOCTORS.get(doctorId));
    }

    static List<SchedulableDoctorDto> listActive() {
        return DEMO_DOCTORS.values().stream()
                .filter(DoctorScheduleSnapshot::isEligibleForBooking)
                .map(doc -> new SchedulableDoctorDto(
                        doc.doctorId(),
                        doc.doctorName(),
                        doc.department(),
                        doc.active(),
                        doc.slotDurationMinutes()))
                .toList();
    }

    private static List<ScheduleWindow> allWeekWindows(LocalTime start, LocalTime end, int minutes) {
        var windows = new ArrayList<ScheduleWindow>();
        for (DayOfWeek day : DayOfWeek.values()) {
            windows.add(new ScheduleWindow(day, start, end, minutes));
        }
        return List.copyOf(windows);
    }
}
