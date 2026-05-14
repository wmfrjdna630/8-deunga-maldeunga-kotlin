package com.team8.backend.domain.user.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Primary
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "custom.refresh-token.redis", name = "enabled", havingValue = "true")
public class RedisBackedRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh-token:sessions:";
    private static final String NULL_VALUE = "-";
    private static final long DISABLE_MILLIS = 30_000L;

    private final DbRefreshTokenStore dbRefreshTokenStore;
    private final StringRedisTemplate redisTemplate;
    private final AtomicLong redisDisabledUntil = new AtomicLong(0);
    private final Set<String> invalidatedJtis = ConcurrentHashMap.newKeySet();

    @Override
    public void save(Long userId, String jti, String tokenHash, Instant expiresAt, RefreshTokenMetadata metadata) {
        dbRefreshTokenStore.save(userId, jti, tokenHash, expiresAt, metadata);
        invalidatedJtis.remove(jti);
        cache(new RefreshTokenRecord(userId, jti, tokenHash, expiresAt, null, null));
    }

    @Override
    public Optional<RefreshTokenRecord> findByJti(String jti) {
        Optional<RefreshTokenRecord> cached = findCachedByJti(jti);
        if (cached.isPresent()) {
            return cached;
        }

        Optional<RefreshTokenRecord> record = dbRefreshTokenStore.findByJti(jti);
        record.ifPresent(this::cache);
        return record;
    }

    @Override
    public void markUsed(String jti, Instant usedAt) {
        dbRefreshTokenStore.markUsed(jti, usedAt);
    }

    @Override
    public void replace(String oldJti, String newJti, Instant replacedAt) {
        dbRefreshTokenStore.replace(oldJti, newJti, replacedAt);
        evict(oldJti);
    }

    @Override
    public void revoke(String jti, Instant revokedAt) {
        dbRefreshTokenStore.revoke(jti, revokedAt);
        evict(jti);
    }

    @Override
    public void revokeTokenFamily(String jti, Instant revokedAt) {
        dbRefreshTokenStore.revokeTokenFamily(jti, revokedAt);

        String currentJti = jti;
        while (currentJti != null) {
            evict(currentJti);
            Optional<RefreshTokenRecord> record = dbRefreshTokenStore.findByJti(currentJti);
            if (record.isEmpty()) {
                return;
            }
            currentJti = record.get().replacedByJti();
        }
    }

    private Optional<RefreshTokenRecord> findCachedByJti(String jti) {
        if (isRedisDisabled() || invalidatedJtis.contains(jti)) {
            return Optional.empty();
        }

        try {
            String value = redisTemplate.opsForValue().get(key(jti));
            if (value == null) {
                return Optional.empty();
            }
            return Optional.of(deserialize(value));
        } catch (RuntimeException e) {
            disableRedisTemporarily();
            return Optional.empty();
        }
    }

    private void cache(RefreshTokenRecord record) {
        if (isRedisDisabled() || invalidatedJtis.contains(record.jti())) {
            return;
        }

        Duration ttl = Duration.between(Instant.now(), record.expiresAt());
        if (!ttl.isPositive()) {
            evict(record.jti());
            return;
        }

        try {
            redisTemplate.opsForValue().set(key(record.jti()), serialize(record), ttl);
        } catch (RuntimeException e) {
            disableRedisTemporarily();
        }
    }

    private void evict(String jti) {
        invalidatedJtis.add(jti);

        if (isRedisDisabled()) {
            return;
        }

        try {
            redisTemplate.delete(key(jti));
        } catch (RedisConnectionFailureException e) {
            disableRedisTemporarily();
        } catch (RuntimeException e) {
            disableRedisTemporarily();
        }
    }

    private boolean isRedisDisabled() {
        return System.currentTimeMillis() < redisDisabledUntil.get();
    }

    private void disableRedisTemporarily() {
        redisDisabledUntil.set(System.currentTimeMillis() + DISABLE_MILLIS);
    }

    private String key(String jti) {
        return KEY_PREFIX + jti;
    }

    private String serialize(RefreshTokenRecord record) {
        return String.join("|",
                String.valueOf(record.userId()),
                record.jti(),
                record.tokenHash(),
                String.valueOf(record.expiresAt().toEpochMilli()),
                instantToString(record.revokedAt()),
                nullableToString(record.replacedByJti())
        );
    }

    private RefreshTokenRecord deserialize(String value) {
        String[] parts = value.split("\\|", -1);
        return new RefreshTokenRecord(
                Long.parseLong(parts[0]),
                parts[1],
                parts[2],
                Instant.ofEpochMilli(Long.parseLong(parts[3])),
                stringToInstant(parts[4]),
                stringToNullable(parts[5])
        );
    }

    private String instantToString(Instant instant) {
        return instant == null ? NULL_VALUE : String.valueOf(instant.toEpochMilli());
    }

    private Instant stringToInstant(String value) {
        return NULL_VALUE.equals(value) ? null : Instant.ofEpochMilli(Long.parseLong(value));
    }

    private String nullableToString(String value) {
        return value == null ? NULL_VALUE : value;
    }

    private String stringToNullable(String value) {
        return NULL_VALUE.equals(value) ? null : value;
    }
}
