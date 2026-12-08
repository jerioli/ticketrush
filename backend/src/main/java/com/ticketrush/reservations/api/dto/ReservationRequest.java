package com.ticketrush.reservations.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record ReservationRequest(
        @NotNull UUID eventId,
        @NotEmpty @Size(max = 20) List<UUID> seatIds
) {
}
