package com.ticketrush.auth.application;

import com.ticketrush.common.exception.InvalidTokenException;
import com.ticketrush.rbac.Role;
import com.ticketrush.rbac.RoleName;
import com.ticketrush.users.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String ACCESS_SECRET = "access-secret-that-is-definitely-at-least-32-bytes-long";
    private static final String REFRESH_SECRET = "refresh-secret-that-is-definitely-at-least-32-bytes-long";
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final JwtService jwtService = new JwtService(
            ACCESS_SECRET,
            REFRESH_SECRET,
            15,
            7,
            Clock.fixed(NOW, ZoneOffset.UTC)
    );

    @Test
    void accessTokenContainsUserIdAndRoles() {
        UUID userId = UUID.randomUUID();
        IssuedToken token = jwtService.issueAccessToken(user(userId));

        Claims claims = jwtService.validate(token.value(), TokenType.ACCESS);

        assertEquals(userId, jwtService.userId(claims));
        assertEquals(java.util.List.of("ROLE_CUSTOMER"), claims.get("roles", java.util.List.class));
        assertEquals(NOW.plus(Duration.ofMinutes(15)), token.expiresAt());
    }

    @Test
    void refreshTokenCannotBeUsedAsAccessToken() {
        IssuedToken refresh = jwtService.issueRefreshToken(user(UUID.randomUUID()));

        assertThrows(
                InvalidTokenException.class,
                () -> jwtService.validate(refresh.value(), TokenType.ACCESS)
        );
    }

    private User user(UUID id) {
        User user = new User();
        user.setId(id);
        user.setEmail("customer@example.com");
        user.setRoles(new java.util.HashSet<>(Set.of(new Role(RoleName.CUSTOMER.name()))));
        return user;
    }
}
