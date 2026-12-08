package com.ticketrush.common.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketrush.common.exception.IdempotencyConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();

    @Mock
    private IdempotencyKeyRepository repository;

    private IdempotencyService service;

    @BeforeEach
    void setUp() {
        service = new IdempotencyService(
                repository,
                new ObjectMapper(),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void replaysCompletedRequestWithoutExecutingActionAgain() {
        Map<String, Object> request = Map.of("seatIds", List.of("seat-1"));
        AtomicInteger executions = new AtomicInteger();
        IdempotencyKey[] saved = new IdempotencyKey[1];

        when(repository.findByPrincipalIdAndKey(USER_ID.toString(), "key-1"))
                .thenAnswer(invocation -> saved[0] == null ? Optional.empty() : Optional.of(saved[0]));
        when(repository.saveAndFlush(any(IdempotencyKey.class))).thenAnswer(invocation -> {
            saved[0] = invocation.getArgument(0);
            return saved[0];
        });

        String first = service.execute(
                USER_ID,
                "key-1",
                "POST",
                "/api/v1/reservations",
                request,
                201,
                String.class,
                () -> {
                    executions.incrementAndGet();
                    return "created";
                }
        );
        String second = service.execute(
                USER_ID,
                "key-1",
                "POST",
                "/api/v1/reservations",
                request,
                201,
                String.class,
                () -> {
                    executions.incrementAndGet();
                    return "created";
                }
        );

        assertEquals("created", first);
        assertEquals("created", second);
        assertEquals(1, executions.get());
        assertEquals(IdempotencyStatus.COMPLETED, saved[0].getStatus());
        assertEquals(201, saved[0].getResponseStatus());
    }

    @Test
    void rejectsKeyReuseWithDifferentPayload() {
        Map<String, Object> request = Map.of("seatIds", List.of("seat-1"));
        IdempotencyKey[] saved = new IdempotencyKey[1];

        when(repository.findByPrincipalIdAndKey(USER_ID.toString(), "key-1"))
                .thenAnswer(invocation -> saved[0] == null ? Optional.empty() : Optional.of(saved[0]));
        when(repository.saveAndFlush(any(IdempotencyKey.class))).thenAnswer(invocation -> {
            saved[0] = invocation.getArgument(0);
            return saved[0];
        });

        service.execute(
                USER_ID,
                "key-1",
                "POST",
                "/api/v1/reservations",
                request,
                201,
                String.class,
                () -> "created"
        );

        assertThrows(
                IdempotencyConflictException.class,
                () -> service.execute(
                        USER_ID,
                        "key-1",
                        "POST",
                        "/api/v1/reservations",
                        Map.of("seatIds", List.of("seat-2")),
                        201,
                        String.class,
                        () -> "created"
                )
        );
    }
}
