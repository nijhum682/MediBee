package com.medibee.identitystaffservice.directory;

import com.medibee.identitystaffservice.directory.DirectoryDtos.CreateScheduleSlotRequest;
import com.medibee.identitystaffservice.directory.DirectoryDtos.DoctorScheduleSlotResponse;
import com.medibee.identitystaffservice.security.JwtClaims;
import com.medibee.identitystaffservice.staff.DoctorAssignmentService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/identity/staff/me/assigned-schedules")
@PreAuthorize("hasRole('ASSISTANT')")
public class AssistantScheduleController {
    private final DoctorAssignmentService assignments;
    private final DoctorDirectoryService directory;

    public AssistantScheduleController(DoctorAssignmentService assignments, DoctorDirectoryService directory) {
        this.assignments = assignments;
        this.directory = directory;
    }

    @GetMapping
    public List<DoctorScheduleSlotResponse> list(@AuthenticationPrincipal JwtClaims assistant) {
        return directory.listDoctorSchedules(doctorId(assistant));
    }

    @PostMapping
    public synchronized DoctorScheduleSlotResponse add(@AuthenticationPrincipal JwtClaims assistant,
            @Valid @RequestBody CreateScheduleSlotRequest request) {
        UUID doctor = doctorId(assistant);
        checkWindowLimit(doctor, request.dayOfWeek());
        return directory.addScheduleSlot(doctor, request);
    }

    @PatchMapping("/{slotId}/toggle")
    public synchronized DoctorScheduleSlotResponse toggle(@AuthenticationPrincipal JwtClaims assistant, @PathVariable UUID slotId) {
        UUID doctor = doctorId(assistant);
        var window = directory.listDoctorSchedules(doctor).stream()
                .filter(item -> item.id().equals(slotId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!window.active()) checkWindowLimit(doctor, window.dayOfWeek());
        return directory.toggleScheduleSlot(doctor, slotId);
    }

    @DeleteMapping("/{slotId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public synchronized void delete(@AuthenticationPrincipal JwtClaims assistant, @PathVariable UUID slotId) {
        directory.deleteScheduleSlot(doctorId(assistant), slotId);
    }

    private void checkWindowLimit(UUID doctor, java.time.DayOfWeek day) {
        long active = directory.listDoctorSchedules(doctor).stream()
                .filter(window -> window.active() && window.dayOfWeek() == day).count();
        if (active >= 2) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Up to two active windows per day");
        }
    }

    private UUID doctorId(JwtClaims assistant) {
        return assignments.getActiveAssignmentByAssistant(assistant.userId()).doctorId();
    }
}
