package com.ticketrush.venues.api.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

public record VenueSeatGenerationRequest(@Size(max = 10000) List<String> unusableLabels) {
    public List<String> unusable() {
        return unusableLabels == null ? List.of() : unusableLabels;
    }
}
