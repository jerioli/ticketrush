package com.ticketrush.events.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.events.api.dto.EventRequest;
import com.ticketrush.events.api.dto.EventResponse;
import com.ticketrush.events.application.EventService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService eventService;

    public EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public Page<EventResponse> list(@PageableDefault(size = 20) Pageable pageable) {
        return eventService.discover(pageable);
    }

    @GetMapping("/{eventId}")
    public EventResponse get(@PathVariable UUID eventId) {
        return eventService.get(eventId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventResponse create(
            @AuthenticationPrincipal AuthUserDetails principal,
            @Valid @RequestBody EventRequest request
    ) {
        return eventService.create(principal.getId(), request);
    }

    @PutMapping("/{eventId}")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventResponse update(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId,
            @Valid @RequestBody EventRequest request
    ) {
        return eventService.update(principal.getId(), eventId, request);
    }

    @PostMapping("/{eventId}/publish")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventResponse publish(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId
    ) {
        return eventService.publish(principal.getId(), eventId);
    }

    @PostMapping("/{eventId}/on-sale")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventResponse startSale(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId
    ) {
        return eventService.startSale(principal.getId(), eventId);
    }

    @PostMapping("/{eventId}/cancel")
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public EventResponse cancel(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId
    ) {
        return eventService.cancel(principal.getId(), eventId);
    }
}
