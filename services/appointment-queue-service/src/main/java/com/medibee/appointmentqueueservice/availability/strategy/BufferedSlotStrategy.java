package com.medibee.appointmentqueueservice.availability.strategy;

import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Buffered slot strategy leaving turnaround minutes between consecutive consultations.
 */
@Component
@Order(1)
public class BufferedSlotStrategy implements SlotAllocationStrategy {

    @Override
    public boolean supports(ScheduleWindow window) {
        return window.bufferMinutes() != null && window.bufferMinutes() > 0;
    }

    @Override
    public List<SlotInterval> allocate(ScheduleWindow window, int durationMinutes) {
        int buffer = window.bufferMinutes() != null ? Math.max(window.bufferMinutes(), 0) : 0;
        int stepMinutes = durationMinutes + buffer;
        var intervals = new ArrayList<SlotInterval>();
        LocalTime cursor = window.startTime();
        while (!cursor.plusMinutes(durationMinutes).isAfter(window.endTime())) {
            LocalTime slotEnd = cursor.plusMinutes(durationMinutes);
            if (!slotEnd.isAfter(cursor)) {
                break;
            }
            intervals.add(new SlotInterval(cursor, slotEnd));
            LocalTime nextStart = cursor.plusMinutes(stepMinutes);
            if (!nextStart.isAfter(cursor)) {
                break;
            }
            cursor = nextStart;
        }
        return List.copyOf(intervals);
    }
}
