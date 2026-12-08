package com.ticketrush.events.api.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.UUID;

public record EventRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
        @Size(max = 5000) String description,
        @NotNull UUID venueId,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        @NotNull Instant saleStartAt,
        @NotNull Instant saleEndAt,
        @NotNull @Positive Integer maxPerCustomer,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        boolean waitingRoomEnabled,
        @Positive Integer waitingRoomCapacity
) {
}
