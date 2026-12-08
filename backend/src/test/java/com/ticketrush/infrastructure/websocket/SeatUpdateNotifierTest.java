package com.ticketrush.infrastructure.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketrush.infrastructure.outbox.OutboxEventMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SeatUpdateNotifierTest {

    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID RESERVATION_ID = UUID.randomUUID();

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private SeatUpdateNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new SeatUpdateNotifier(messagingTemplate, new ObjectMapper());
    }

    @Test
    void broadcastsReservationEventToEventSeatTopic() {
        OutboxEventMessage message = new OutboxEventMessage(
                UUID.randomUUID(),
                "RESERVATION",
                RESERVATION_ID,
                "RESERVATION_CREATED",
                "{\"reservationId\":\"" + RESERVATION_ID + "\",\"eventId\":\"" + EVENT_ID + "\"}"
        );

        notifier.onOutboxEvent(message);

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSend(
                eq("/topic/events/" + EVENT_ID + "/seats"),
                payloadCaptor.capture()
        );
        Map<?, ?> payload = (Map<?, ?>) payloadCaptor.getValue();
        assertEquals("RESERVATION_CREATED", payload.get("type"));
        assertEquals(RESERVATION_ID, payload.get("aggregateId"));
    }

    @Test
    void ignoresNonReservationEvents() {
        notifier.onOutboxEvent(new OutboxEventMessage(
                UUID.randomUUID(),
                "TICKET",
                UUID.randomUUID(),
                "TICKET_CHECKED_IN",
                "{\"eventId\":\"" + EVENT_ID + "\"}"
        ));

        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void ignoresReservationEventsWithoutEventId() {
        notifier.onOutboxEvent(new OutboxEventMessage(
                UUID.randomUUID(),
                "RESERVATION",
                RESERVATION_ID,
                "TICKETS_ISSUED",
                "{\"reservationId\":\"" + RESERVATION_ID + "\"}"
        ));

        verifyNoInteractions(messagingTemplate);
    }
}
