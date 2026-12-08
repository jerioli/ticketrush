package com.ticketrush.reservations.api.dto;

import com.ticketrush.reservations.ReservationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID eventId,
        ReservationStatus status,
        Instant expiresAt,
        Instant serverNow,
        List<ReservedSeatDto> seats,
        Long totalMinor
) {
}
