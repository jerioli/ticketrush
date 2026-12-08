package com.ticketrush.reservations.api.dto;

import com.ticketrush.events.TicketCategoryCode;

import java.util.UUID;

public record ReservedSeatDto(
        UUID seatId,
        String label,
        String categoryName,
        TicketCategoryCode categoryCode,
        Long priceMinor
) {
}
