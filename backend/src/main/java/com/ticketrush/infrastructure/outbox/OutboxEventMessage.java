package com.ticketrush.infrastructure.outbox;

import java.util.UUID;

public record OutboxEventMessage(
        UUID id,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        String payload
) {
}
