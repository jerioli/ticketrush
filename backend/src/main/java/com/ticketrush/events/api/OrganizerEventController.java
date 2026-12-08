package com.ticketrush.events.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.events.api.dto.EventResponse;
import com.ticketrush.events.application.EventService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizer/events")
@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
public class OrganizerEventController {

    private final EventService eventService;

    public OrganizerEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    public List<EventResponse> list(@AuthenticationPrincipal AuthUserDetails principal) {
        return eventService.listForOrganizer(principal.getId());
    }
}
