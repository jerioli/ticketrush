package com.ticketrush.venues.api.dto;

import java.time.Instant;
import java.util.UUID;

public record VenueResponse(
        UUID id,
        String name,
        String address,
        String city,
        String country,
        String timezone,
        Integer capacity,
        Instant createdAt
) {
}
