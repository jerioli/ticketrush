package com.ticketrush.tickets.api.dto;

import com.ticketrush.tickets.TicketStatus;

import java.util.UUID;

public record TicketResponse(
        UUID id,
        String code,
        UUID eventId,
        String seatLabel,
        TicketStatus status
) {
}
