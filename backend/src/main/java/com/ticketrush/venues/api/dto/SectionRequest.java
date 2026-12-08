package com.ticketrush.venues.api.dto;

import com.ticketrush.events.TicketCategoryCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SectionRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull TicketCategoryCode defaultCategory,
        @NotNull @Positive Integer rowsCount,
        @NotNull @Positive Integer seatsPerRow
) {
}
