package com.ticketrush.auth.application;

import com.ticketrush.common.exception.InvalidTokenException;
import com.ticketrush.rbac.Role;
import com.ticketrush.users.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey accessKey;
    private final SecretKey refreshKey;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final Clock clock;

    public JwtService(
            @Value("${security.jwt.access-secret}") String accessSecret,
            @Value("${security.jwt.refresh-secret}") String refreshSecret,
            @Value("${security.jwt.access-ttl-minutes}") long accessTtlMinutes,
            @Value("${security.jwt.refresh-ttl-days}") long refreshTtlDays,
            Clock clock
    ) {
        this.accessKey = toKey(accessSecret);
        this.refreshKey = toKey(refreshSecret);
        this.accessTtl = Duration.ofMinutes(accessTtlMinutes);
        this.refreshTtl = Duration.ofDays(refreshTtlDays);
        this.clock = clock;
    }

    public IssuedToken issueAccessToken(User user) {
        return issue(user, TokenType.ACCESS, accessKey, accessTtl);
    }

    public IssuedToken issueRefreshToken(User user) {
        return issue(user, TokenType.REFRESH, refreshKey, refreshTtl);
    }

    public Claims validate(String token, TokenType expectedType) {
        SecretKey key = expectedType == TokenType.ACCESS ? accessKey : refreshKey;
        try {
            Jws<Claims> jws = Jwts.parser()
                    .clock(() -> Date.from(clock.instant()))
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token);
            Claims claims = jws.getPayload();
            if (!expectedType.claimValue().equals(claims.get("typ", String.class))) {
                throw new InvalidTokenException("Unexpected token type");
            }
            return claims;
        } catch (InvalidTokenException exception) {
            throw exception;
        } catch (JwtException | IllegalArgumentException exception) {
            throw new InvalidTokenException("Token is invalid or expired");
        }
    }

    public UUID userId(Claims claims) {
        try {
            return UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException exception) {
            throw new InvalidTokenException("Token subject is invalid");
        }
    }

    private IssuedToken issue(User user, TokenType tokenType, SecretKey key, Duration ttl) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);
        String jti = UUID.randomUUID().toString();
        List<String> roles = user.getRoles().stream()
                .map(Role::getName)
                .map(name -> "ROLE_" + name)
                .toList();

        Map<String, Object> claims = new HashMap<>();
        claims.put("typ", tokenType.claimValue());
        claims.put("roles", roles);

        String token = Jwts.builder()
                .claims(claims)
                .subject(user.getId().toString())
                .id(jti)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();

        return new IssuedToken(token, jti, expiresAt);
    }

    private SecretKey toKey(String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT secrets must be at least 32 bytes");
        }
        return Keys.hmacShaKeyFor(bytes);
    }
}
