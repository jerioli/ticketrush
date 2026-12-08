package com.ticketrush.reservations.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.common.idempotency.IdempotencyService;
import com.ticketrush.common.ratelimit.RateLimitService;
import com.ticketrush.reservations.api.dto.ReservationRequest;
import com.ticketrush.reservations.api.dto.ReservationResponse;
import com.ticketrush.reservations.application.ReservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;
    private final IdempotencyService idempotencyService;
    private final RateLimitService rateLimitService;

    public ReservationController(
            ReservationService reservationService,
            IdempotencyService idempotencyService,
            RateLimitService rateLimitService
    ) {
        this.reservationService = reservationService;
        this.idempotencyService = idempotencyService;
        this.rateLimitService = rateLimitService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> reserve(
            @AuthenticationPrincipal AuthUserDetails principal,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody ReservationRequest request
    ) {
        ReservationResponse response = idempotencyService.execute(
                principal.getId(),
                idempotencyKey,
                "POST",
                "/api/v1/reservations",
                request,
                HttpStatus.CREATED.value(),
                ReservationResponse.class,
                () -> {
                    rateLimitService.require(
                            "reservation-create:" + principal.getId(),
                            10,
                            Duration.ofMinutes(1)
                    );
                    return reservationService.reserve(principal.getId(), request);
                }
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{reservationId}")
    public ReservationResponse get(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID reservationId
    ) {
        return reservationService.get(principal.getId(), reservationId);
    }

    @DeleteMapping("/{reservationId}")
    public ReservationResponse cancel(
            @AuthenticationPrincipal AuthUserDetails principal,
            @PathVariable UUID reservationId,
            @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        return idempotencyService.execute(
                principal.getId(),
                idempotencyKey,
                "DELETE",
                "/api/v1/reservations/" + reservationId,
                reservationId,
                HttpStatus.OK.value(),
                ReservationResponse.class,
                () -> reservationService.cancel(principal.getId(), reservationId)
        );
    }
}
