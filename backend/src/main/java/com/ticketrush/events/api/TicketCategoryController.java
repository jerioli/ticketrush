package com.ticketrush.events.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.events.api.dto.TicketCategoryRequest;
import com.ticketrush.events.api.dto.TicketCategoryResponse;
import com.ticketrush.events.application.TicketCategoryService;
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
@RequestMapping("/api/v1/events/{eventId}/ticket-categories")
public class TicketCategoryController {

    private final TicketCategoryService categoryService;

    public TicketCategoryController(TicketCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<TicketCategoryResponse> list(@PathVariable UUID eventId) {
        return categoryService.list(eventId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
    public TicketCategoryResponse create(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID eventId,
            @Valid @RequestBody TicketCategoryRequest request
    ) {
        return categoryService.create(principal.getId(), eventId, request);
    }
}
