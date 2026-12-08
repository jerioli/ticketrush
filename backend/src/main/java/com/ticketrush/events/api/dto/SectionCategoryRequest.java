package com.ticketrush.events.api.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SectionCategoryRequest(
        @NotNull UUID sectionId,
        @NotNull UUID categoryId
) {
}
