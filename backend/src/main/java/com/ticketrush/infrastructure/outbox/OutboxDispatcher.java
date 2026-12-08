package com.ticketrush.infrastructure.outbox;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
public class OutboxDispatcher {

    private final OutboxEventRepository repository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public OutboxDispatcher(
            OutboxEventRepository repository,
            ApplicationEventPublisher eventPublisher,
            Clock clock
    ) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.outbox.dispatch-ms:5000}")
    @Transactional
    public void dispatch() {
        List<UUID> eventIds = repository.findPendingIds(100);
        for (UUID eventId : eventIds) {
            dispatchOne(eventId);
        }
    }

    private void dispatchOne(UUID eventId) {
        OutboxEvent event = repository.findByIdForUpdate(eventId).orElse(null);
        if (event == null || (event.getStatus() != OutboxStatus.PENDING
                && event.getStatus() != OutboxStatus.PROCESSING
                && event.getStatus() != OutboxStatus.FAILED)) {
            return;
        }

        event.setStatus(OutboxStatus.PROCESSING);
        event.setAttempts(event.getAttempts() + 1);
        try {
            eventPublisher.publishEvent(new OutboxEventMessage(
                    event.getId(),
                    event.getAggregateType(),
                    event.getAggregateId(),
                    event.getEventType(),
                    event.getPayload()
            ));
            event.setStatus(OutboxStatus.PROCESSED);
            event.setProcessedAt(clock.instant());
            event.setLastError(null);
        } catch (RuntimeException exception) {
            event.setStatus(OutboxStatus.FAILED);
            event.setAvailableAt(clock.instant().plus(Duration.ofSeconds(30)));
            event.setLastError(String.valueOf(exception.getMessage()));
        }
    }
}
