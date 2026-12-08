package com.ticketrush.seats.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.events.api.dto.EventSeatGenerationRequest;
import com.ticketrush.events.api.dto.EventSeatGenerationResponse;
import com.ticketrush.seats.api.dto.SeatMapResponse;
import com.ticketrush.seats.application.SeatInventoryService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events/{eventId}")
public class SeatController {

    private final SeatInventoryService seatInventoryService;

    public SeatController(SeatInventoryService seatInventoryService) {
        this.seatInventoryService = seatInventoryService;
    }

    @GetMapping("/seat-map")
    public SeatMapResponse getSeatMap(@PathVariable UUID eventId) {
        return seatInventoryService.getSeatMap(eventId);
    }

    @PostMapping("/seats:generate")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventSeatGenerationResponse generate(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId,
            @Valid @RequestBody EventSeatGenerationRequest request
    ) {
        return seatInventoryService.generate(principal.getId(), eventId, request);
    }
}
