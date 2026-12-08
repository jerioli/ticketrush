package com.ticketrush.events.api.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record EventSeatGenerationRequest(
        @NotEmpty List<SectionCategoryRequest> assignments
) {
}
