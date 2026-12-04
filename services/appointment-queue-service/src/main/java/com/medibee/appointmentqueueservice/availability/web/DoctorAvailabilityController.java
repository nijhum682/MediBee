package com.medibee.appointmentqueueservice.availability.web;

import com.medibee.appointmentqueueservice.availability.model.DoctorAvailabilityResponse;
import com.medibee.appointmentqueueservice.availability.model.SchedulableDoctorDto;
import com.medibee.appointmentqueueservice.availability.service.DoctorAvailabilityService;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints exposing doctor availability and slot computation.
 */
@RestController
@RequestMapping("/api/v1/appointments")
public class DoctorAvailabilityController {

    private final DoctorAvailabilityService availabilityService;

    public DoctorAvailabilityController(DoctorAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/availability/doctors")
    public List<SchedulableDoctorDto> listSchedulableDoctors() {
        return availabilityService.listSchedulableDoctors();
    }

    @GetMapping("/doctors/{doctorId}/availability")
    public DoctorAvailabilityResponse getDoctorAvailability(
            @PathVariable UUID doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return availabilityService.getAvailability(doctorId, date);
    }
}
