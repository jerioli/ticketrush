package com.ticketrush.seats.api.dto;

import java.util.List;
import java.util.UUID;

public record SeatSectionDto(
        UUID sectionId,
        String sectionName,
        List<SeatDto> seats
) {
}
