package com.ticketrush.events.api.dto;

import com.ticketrush.events.TicketCategoryCode;

import java.util.UUID;

public record TicketCategoryResponse(
        UUID id,
        String name,
        TicketCategoryCode categoryCode,
        Long priceMinor,
        String currency,
        String description
) {
}
