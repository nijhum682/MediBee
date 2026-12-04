package com.medibee.appointmentqueueservice.availability.strategy;

import com.medibee.appointmentqueueservice.availability.model.ScheduleWindow;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Selects the matching SlotAllocationStrategy for a doctor's schedule window.
 */
@Component
public class SlotAllocationStrategyResolver {

    private final List<SlotAllocationStrategy> strategies;

    public SlotAllocationStrategyResolver(List<SlotAllocationStrategy> strategies) {
        this.strategies = strategies;
    }

    public SlotAllocationStrategy resolve(ScheduleWindow window) {
        return strategies.stream()
                .filter(strategy -> strategy.supports(window))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No SlotAllocationStrategy available"));
    }
}
