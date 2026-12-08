package com.ticketrush.common.ratelimit;

import com.ticketrush.common.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimitServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void allowsRequestsWithinLimit() {
        assertDoesNotThrow(() -> {
            rateLimitService.require("user-1", 2, Duration.ofMinutes(1));
            rateLimitService.require("user-1", 2, Duration.ofMinutes(1));
        });
    }

    @Test
    void rejectsRequestsOverLimit() {
        rateLimitService.require("user-1", 2, Duration.ofMinutes(1));
        rateLimitService.require("user-1", 2, Duration.ofMinutes(1));

        assertThrows(
                RateLimitExceededException.class,
                () -> rateLimitService.require("user-1", 2, Duration.ofMinutes(1))
        );
    }

    @Test
    void tracksBucketsIndependently() {
        rateLimitService.require("user-1", 1, Duration.ofMinutes(1));

        assertDoesNotThrow(() -> rateLimitService.require("user-2", 1, Duration.ofMinutes(1)));
    }
}
