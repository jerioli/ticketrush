package com.ticketrush.tickets.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.tickets.api.dto.TicketResponse;
import com.ticketrush.tickets.application.CheckInService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizer/check-in")
@PreAuthorize("hasAnyRole('ORGANIZER','ADMIN')")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping("/{code}")
    public TicketResponse checkIn(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable String code
    ) {
        return checkInService.checkIn(principal.getId(), code);
    }
}
