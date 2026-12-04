package com.medibee.appointmentqueueservice.availability;

import static org.assertj.core.api.Assertions.assertThat;

import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import com.medibee.appointmentqueueservice.availability.strategy.BufferedSlotStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.FixedIntervalSlotStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategy;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategy.SlotInterval;
import com.medibee.appointmentqueueservice.availability.strategy.SlotAllocationStrategyResolver;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotAllocationStrategyTest {

    private final SlotAllocationStrategyResolver resolver = new SlotAllocationStrategyResolver(
            List.of(new BufferedSlotStrategy(), new FixedIntervalSlotStrategy()));

    @Test
    void selectsFixedIntervalStrategyWhenNoBufferConfigured() {
        var window = new ScheduleWindow(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15);
        SlotAllocationStrategy strategy = resolver.resolve(window);

        assertThat(strategy).isInstanceOf(FixedIntervalSlotStrategy.class);
        List<SlotInterval> slots = strategy.allocate(window, 15);
        assertThat(slots).containsExactly(
                new SlotInterval(LocalTime.of(9, 0), LocalTime.of(9, 15)),
                new SlotInterval(LocalTime.of(9, 15), LocalTime.of(9, 30)),
                new SlotInterval(LocalTime.of(9, 30), LocalTime.of(9, 45)),
                new SlotInterval(LocalTime.of(9, 45), LocalTime.of(10, 0)));
    }

    @Test
    void selectsBufferedStrategyWhenTurnaroundBufferConfigured() {
        var window = new ScheduleWindow(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0), 15, 5);
        SlotAllocationStrategy strategy = resolver.resolve(window);

        assertThat(strategy).isInstanceOf(BufferedSlotStrategy.class);
        List<SlotInterval> slots = strategy.allocate(window, 15);
        assertThat(slots).containsExactly(
                new SlotInterval(LocalTime.of(9, 0), LocalTime.of(9, 15)),
                new SlotInterval(LocalTime.of(9, 20), LocalTime.of(9, 35)),
                new SlotInterval(LocalTime.of(9, 40), LocalTime.of(9, 55)));
    }
}
