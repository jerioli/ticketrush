package com.ticketrush.infrastructure.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketrush.infrastructure.outbox.OutboxEventMessage;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.UUID;

@Component
public class SeatUpdateNotifier {

    private static final String RESERVATION_PREFIX = "RESERVATION_";

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public SeatUpdateNotifier(
            SimpMessagingTemplate messagingTemplate,
            ObjectMapper objectMapper
    ) {
        this.messagingTemplate = messagingTemplate;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOutboxEvent(OutboxEventMessage message) {
        if (!message.eventType().startsWith(RESERVATION_PREFIX)) {
            return;
        }

        JsonNode payload;
        try {
            payload = objectMapper.readTree(message.payload());
        } catch (Exception exception) {
            return;
        }
        JsonNode eventIdNode = payload.get("eventId");
        if (eventIdNode == null) {
            return;
        }

        UUID eventId;
        try {
            eventId = UUID.fromString(eventIdNode.asText());
        } catch (IllegalArgumentException exception) {
            return;
        }

        messagingTemplate.convertAndSend(
                "/topic/events/" + eventId + "/seats",
                Map.of(
                        "type", message.eventType(),
                        "aggregateId", message.aggregateId(),
                        "payload", payload
                )
        );
    }
}
