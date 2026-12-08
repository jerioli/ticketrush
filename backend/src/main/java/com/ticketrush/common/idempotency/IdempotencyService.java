package com.ticketrush.common.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ticketrush.common.exception.IdempotencyConflictException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class IdempotencyService {

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public IdempotencyService(
            IdempotencyKeyRepository repository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public <T> T execute(
            UUID principalId,
            String key,
            String method,
            String path,
            Object request,
            int responseStatus,
            Class<T> responseType,
            Supplier<T> action
    ) {
        String requestHash = hash(toJson(request));
        Optional<IdempotencyKey> existing = repository.findByPrincipalIdAndKey(principalId.toString(), key);
        if (existing.isPresent()) {
            return replay(existing.get(), requestHash, responseType);
        }

        Instant now = clock.instant();
        IdempotencyKey record = new IdempotencyKey();
        record.setPrincipalId(principalId.toString());
        record.setKey(key);
        record.setMethod(method);
        record.setPath(path);
        record.setRequestHash(requestHash);
        record.setStatus(IdempotencyStatus.PENDING);
        record.setCreatedAt(now);
        record.setExpiresAt(now.plus(Duration.ofHours(24)));

        try {
            repository.saveAndFlush(record);
        } catch (org.springframework.dao.DataIntegrityViolationException exception) {
            throw new IdempotencyConflictException("Idempotency key is already in use");
        }

        T result = action.get();
        record.setStatus(IdempotencyStatus.COMPLETED);
        record.setResponseStatus(responseStatus);
        record.setResponseBody(toJson(result));
        return result;
    }

    private <T> T replay(IdempotencyKey record, String requestHash, Class<T> responseType) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new IdempotencyConflictException("Idempotency key was used with a different request");
        }
        if (record.getStatus() != IdempotencyStatus.COMPLETED || record.getResponseBody() == null) {
            throw new IdempotencyConflictException("Original request with this key is still processing");
        }
        try {
            return objectMapper.readValue(record.getResponseBody(), responseType);
        } catch (JsonProcessingException exception) {
            throw new IdempotencyConflictException("Stored response could not be replayed");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize value", exception);
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
