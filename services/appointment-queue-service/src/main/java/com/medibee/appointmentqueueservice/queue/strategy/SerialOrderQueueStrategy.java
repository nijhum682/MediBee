package com.medibee.appointmentqueueservice.queue.strategy;

import com.medibee.appointmentqueueservice.domain.QueueEntryStatus;
import com.medibee.appointmentqueueservice.queue.model.QueueEntryDto;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Strategy selecting the next WAITING patient in ascending serial-number order.
 */
@Component
public class SerialOrderQueueStrategy {

    public Optional<QueueEntryDto> selectNext(List<QueueEntryDto> entries) {
        return entries.stream()
                .filter(entry -> entry.status() == QueueEntryStatus.WAITING)
                .min(Comparator.comparingInt(QueueEntryDto::serialNumber));
    }
}
