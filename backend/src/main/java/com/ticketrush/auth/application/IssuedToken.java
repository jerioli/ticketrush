package com.ticketrush.auth.application;

import java.time.Instant;

public record IssuedToken(String value, String id, Instant expiresAt) {
}
