package com.ticketrush.venues.api.dto;

import com.ticketrush.events.TicketCategoryCode;

import java.util.UUID;

public record SectionResponse(
        UUID id,
        String name,
        TicketCategoryCode defaultCategory,
        Integer rowsCount,
        Integer seatsPerRow
) {
}
