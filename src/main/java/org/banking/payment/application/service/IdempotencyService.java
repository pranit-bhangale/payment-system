package org.banking.payment.application.service;

import org.banking.payment.domain.exception.IdempotencyConflictException;
import org.banking.payment.infrastructure.persistence.entity.IdempotencyKeyEntity;
import org.banking.payment.infrastructure.persistence.repository.IdempotencyKeyRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class IdempotencyService {

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Duration ttl;

    public IdempotencyService(
            IdempotencyKeyRepository repository,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${payment.idempotency.ttl-hours:24}") long ttlHours
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.ttl = Duration.ofHours(ttlHours);
    }

    @Transactional(readOnly = true)
    public <T> Optional<T> findCachedResponse(String key, Object requestBody, Class<T> responseType) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        String hash = hashRequest(requestBody);
        Optional<IdempotencyKeyEntity> existing = repository.findByIdempotencyKey(key);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        IdempotencyKeyEntity entity = existing.get();
        if (!entity.getRequestHash().equals(hash)) {
            throw new IdempotencyConflictException("Idempotency-Key already used with a different request payload");
        }
        if (entity.getResponseBody() == null) {
            return Optional.empty();
        }
        return Optional.of(objectMapper.readValue(entity.getResponseBody(), responseType));
    }

    @Transactional
    public void storeResponse(String key, Object requestBody, int statusCode, Object responseBody) {
        if (key == null || key.isBlank()) {
            return;
        }
        Instant now = clock.instant();
        IdempotencyKeyEntity entity = IdempotencyKeyEntity.builder()
                .id(UUID.randomUUID())
                .idempotencyKey(key)
                .requestHash(hashRequest(requestBody))
                .responseStatus(statusCode)
                .responseBody(objectMapper.writeValueAsString(responseBody))
                .expiresAt(now.plus(ttl))
                .createdAt(now)
                .updatedAt(now)
                .build();
        repository.save(entity);
    }

    private String hashRequest(Object requestBody) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(requestBody);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(json));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
