package com.ticketrush.venues.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.venues.api.dto.SeatGenerationResponse;
import com.ticketrush.venues.api.dto.SectionRequest;
import com.ticketrush.venues.api.dto.SectionResponse;
import com.ticketrush.venues.api.dto.VenueRequest;
import com.ticketrush.venues.api.dto.VenueResponse;
import com.ticketrush.venues.api.dto.VenueSeatGenerationRequest;
import com.ticketrush.venues.application.VenueService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/venues")
@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VenueResponse create(
            @AuthenticationPrincipal AuthUserDetails principal,
            @Valid @RequestBody VenueRequest request
    ) {
        return venueService.create(principal.getId(), request);
    }

    @GetMapping("/{venueId}")
    public VenueResponse get(@PathVariable UUID venueId) {
        return venueService.get(venueId);
    }

    @PostMapping("/{venueId}/sections")
    @ResponseStatus(HttpStatus.CREATED)
    public SectionResponse addSection(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID venueId,
            @Valid @RequestBody SectionRequest request
    ) {
        return venueService.addSection(principal.getId(), venueId, request);
    }

    @GetMapping("/{venueId}/sections")
    public List<SectionResponse> listSections(@PathVariable UUID venueId) {
        return venueService.listSections(venueId);
    }

    @PostMapping("/{venueId}/sections/{sectionId}/seats:generate")
    public SeatGenerationResponse generateSeats(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID venueId,
            @PathVariable UUID sectionId,
            @Valid @RequestBody VenueSeatGenerationRequest request
    ) {
        return venueService.generateSeats(principal.getId(), venueId, sectionId, request);
    }
}
