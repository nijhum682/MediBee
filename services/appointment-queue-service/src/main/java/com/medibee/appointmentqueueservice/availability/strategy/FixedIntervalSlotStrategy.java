package com.medibee.appointmentqueueservice.availability.strategy;

import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Standard fixed-interval slot strategy with contiguous back-to-back consultation slots.
 */
@Component
@Order(2)
public class FixedIntervalSlotStrategy implements SlotAllocationStrategy {

    @Override
    public boolean supports(ScheduleWindow window) {
        return window.bufferMinutes() == null || window.bufferMinutes() <= 0;
    }

    @Override
    public List<SlotInterval> allocate(ScheduleWindow window, int durationMinutes) {
        var intervals = new ArrayList<SlotInterval>();
        LocalTime cursor = window.startTime();
        while (!cursor.plusMinutes(durationMinutes).isAfter(window.endTime())) {
            LocalTime slotEnd = cursor.plusMinutes(durationMinutes);
            if (!slotEnd.isAfter(cursor)) {
                break;
            }
            intervals.add(new SlotInterval(cursor, slotEnd));
            cursor = slotEnd;
        }
        return List.copyOf(intervals);
    }
}
