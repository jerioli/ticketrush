package com.ticketrush.seats.api.dto;

import com.ticketrush.events.TicketCategoryCode;
import com.ticketrush.seats.SeatStatus;

import java.util.UUID;

public record SeatDto(
        UUID id,
        String label,
        String sectionName,
        String rowLabel,
        String seatNumber,
        TicketCategoryCode categoryCode,
        Long priceMinor,
        SeatStatus status
) {
}
