package com.ticketrush.events.api.dto;

import com.ticketrush.events.EventStatus;

import java.time.Instant;
import java.util.UUID;

public record EventResponse(
        UUID id,
        String title,
        String slug,
        String description,
        String bannerUrl,
        UUID venueId,
        String venueName,
        Instant startsAt,
        Instant endsAt,
        Instant saleStartAt,
        Instant saleEndAt,
        EventStatus status,
        Integer maxPerCustomer,
        String currency,
        boolean waitingRoomEnabled,
        Integer waitingRoomCapacity,
        Instant createdAt
) {
}
