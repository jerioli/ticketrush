package com.ticketrush.infrastructure.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxDispatcherTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID EVENT_ID = UUID.randomUUID();

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private OutboxDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new OutboxDispatcher(
                repository,
                eventPublisher,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void dispatchMarksEventProcessed() {
        OutboxEvent event = event();

        when(repository.findPendingIds(100)).thenReturn(List.of(EVENT_ID));
        when(repository.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));

        dispatcher.dispatch();

        assertEquals(OutboxStatus.PROCESSED, event.getStatus());
        assertEquals(NOW, event.getProcessedAt());
        assertEquals(1, event.getAttempts());
        verify(eventPublisher).publishEvent(any(OutboxEventMessage.class));
    }

    @Test
    void dispatchMarksEventFailedWhenPublishingThrows() {
        OutboxEvent event = event();

        when(repository.findPendingIds(100)).thenReturn(List.of(EVENT_ID));
        when(repository.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        doThrow(new RuntimeException("boom")).when(eventPublisher).publishEvent(any(OutboxEventMessage.class));

        dispatcher.dispatch();

        assertEquals(OutboxStatus.FAILED, event.getStatus());
        assertEquals("boom", event.getLastError());
        assertEquals(NOW.plusSeconds(30), event.getAvailableAt());
    }

    private OutboxEvent event() {
        OutboxEvent event = new OutboxEvent();
        event.setId(EVENT_ID);
        event.setAggregateType("RESERVATION");
        event.setAggregateId(UUID.randomUUID());
        event.setEventType("RESERVATION_CREATED");
        event.setPayload("{}");
        event.setStatus(OutboxStatus.PENDING);
        event.setAvailableAt(NOW);
        event.setAttempts(0);
        return event;
    }
}
