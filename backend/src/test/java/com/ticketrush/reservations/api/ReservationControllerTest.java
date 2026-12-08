package com.ticketrush.reservations.api;

import com.ticketrush.auth.application.AuthUserDetails;
import com.ticketrush.common.exception.GlobalExceptionHandler;
import com.ticketrush.common.idempotency.IdempotencyService;
import com.ticketrush.common.ratelimit.RateLimitService;
import com.ticketrush.reservations.ReservationStatus;
import com.ticketrush.reservations.api.dto.ReservationResponse;
import com.ticketrush.reservations.application.ReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReservationControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID EVENT_ID = UUID.randomUUID();
    private static final UUID SEAT_ID = UUID.randomUUID();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ReservationService reservationService = mock(ReservationService.class);
        IdempotencyService idempotencyService = mock(IdempotencyService.class);
        RateLimitService rateLimitService = mock(RateLimitService.class);
        AuthUserDetails principal = new AuthUserDetails(
                USER_ID,
                "customer@example.com",
                "password-hash",
                true,
                List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
        );
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "password", principal.getAuthorities())
        );

        ReservationResponse response = new ReservationResponse(
                UUID.randomUUID(),
                EVENT_ID,
                ReservationStatus.ACTIVE,
                Instant.parse("2026-01-01T00:05:00Z"),
                Instant.parse("2026-01-01T00:00:00Z"),
                List.of(),
                1500L
        );
        doReturn(response).when(idempotencyService).execute(
                eq(USER_ID),
                eq("idem-1"),
                eq("POST"),
                eq("/api/v1/reservations"),
                any(),
                eq(HttpStatus.CREATED.value()),
                eq(ReservationResponse.class),
                any()
        );

        mockMvc = MockMvcBuilders.standaloneSetup(
                new ReservationController(reservationService, idempotencyService, rateLimitService)
        )
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void reserveReturnsCreatedReservation() throws Exception {
        mockMvc.perform(post("/api/v1/reservations")
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"eventId":"%s","seatIds":["%s"]}
                                """.formatted(EVENT_ID, SEAT_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.eventId").value(EVENT_ID.toString()))
                .andExpect(jsonPath("$.totalMinor").value(1500));
    }
}
