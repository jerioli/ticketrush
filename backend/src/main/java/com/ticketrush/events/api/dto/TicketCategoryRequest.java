package com.ticketrush.events.api.dto;

import com.ticketrush.events.TicketCategoryCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record TicketCategoryRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull TicketCategoryCode categoryCode,
        @NotNull @PositiveOrZero Long priceMinor,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @Size(max = 2000) String description
) {
}
