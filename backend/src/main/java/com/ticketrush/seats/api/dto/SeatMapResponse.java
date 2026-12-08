package com.ticketrush.seats.api.dto;

import com.ticketrush.events.EventStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SeatMapResponse(
        UUID eventId,
        EventStatus eventStatus,
        Instant serverNow,
        List<SeatSectionDto> sections,
        int totalSeats,
        int availableSeats
) {
}
