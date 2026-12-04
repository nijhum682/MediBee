package com.medibee.appointmentqueueservice.availability.strategy;

import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.time.LocalTime;
import java.util.List;

/**
 * Strategy abstraction for generating appointment slot intervals within a schedule window.
 */
public interface SlotAllocationStrategy {

    record SlotInterval(LocalTime startTime, LocalTime endTime) {
    }

    boolean supports(ScheduleWindow window);

    List<SlotInterval> allocate(ScheduleWindow window, int durationMinutes);
}
