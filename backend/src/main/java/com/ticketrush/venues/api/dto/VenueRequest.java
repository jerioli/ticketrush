package com.ticketrush.venues.api.dto;

import jakarta.validation.constraints.*;

public record VenueRequest(
        @NotBlank @Size(max = 255) String name,
        @Size(max = 500) String address,
        @Size(max = 120) String city,
        @Size(max = 120) String country,
        @NotBlank @Size(max = 100) String timezone,
        @NotNull @Positive Integer capacity
) {
}
