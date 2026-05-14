package com.team8.backend.domain.user.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisBackedRefreshTokenStoreTest {

    @Mock private DbRefreshTokenStore dbRefreshTokenStore;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    private RedisBackedRefreshTokenStore refreshTokenStore;

    @BeforeEach
    void setUp() {
        refreshTokenStore = new RedisBackedRefreshTokenStore(dbRefreshTokenStore, redisTemplate);
    }

    @Test
    @DisplayName("Redis 캐시가 있으면 DB를 조회하지 않는다")
    void findByJti_cacheHit_doesNotCallDb() {
        Instant expiresAt = Instant.ofEpochMilli(System.currentTimeMillis() + 60_000);
        String cachedValue = "1|jti|token-hash|" + expiresAt.toEpochMilli() + "|-|-";
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get("refresh-token:sessions:jti")).willReturn(cachedValue);

        Optional<RefreshTokenRecord> result = refreshTokenStore.findByJti("jti");

        assertThat(result).isPresent();
        assertThat(result.get().userId()).isEqualTo(1L);
        assertThat(result.get().jti()).isEqualTo("jti");
        assertThat(result.get().tokenHash()).isEqualTo("token-hash");
        assertThat(result.get().expiresAt()).isEqualTo(expiresAt);
        verify(dbRefreshTokenStore, never()).findByJti(anyString());
    }

    @Test
    @DisplayName("Redis 캐시가 없으면 DB 조회 후 Redis에 캐시한다")
    void findByJti_cacheMiss_fallbackToDbAndCache() {
        Instant expiresAt = Instant.now().plusSeconds(60);
        RefreshTokenRecord record = new RefreshTokenRecord(1L, "jti", "token-hash", expiresAt, null, null);
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get("refresh-token:sessions:jti")).willReturn(null);
        given(dbRefreshTokenStore.findByJti("jti")).willReturn(Optional.of(record));

        Optional<RefreshTokenRecord> result = refreshTokenStore.findByJti("jti");

        assertThat(result).contains(record);
        verify(valueOperations).set(anyString(), anyString(), any(java.time.Duration.class));
    }

    @Test
    @DisplayName("Redis 조회 실패 시 DB로 fallback한다")
    void findByJti_redisFailure_fallbackToDb() {
        RefreshTokenRecord record = new RefreshTokenRecord(
                1L,
                "jti",
                "token-hash",
                Instant.now().plusSeconds(60),
                null,
                null
        );
        given(redisTemplate.opsForValue()).willThrow(new RedisConnectionFailureException("redis down"));
        given(dbRefreshTokenStore.findByJti("jti")).willReturn(Optional.of(record));

        Optional<RefreshTokenRecord> result = refreshTokenStore.findByJti("jti");

        assertThat(result).contains(record);
    }

    @Test
    @DisplayName("교체 시 DB를 먼저 갱신하고 Redis 캐시를 무효화한다")
    void replace_updatesDbAndInvalidatesRedis() {
        refreshTokenStore.replace("old-jti", "new-jti", Instant.now());

        verify(dbRefreshTokenStore).replace(anyString(), anyString(), any(Instant.class));
        verify(redisTemplate).delete("refresh-token:sessions:old-jti");
    }

    @Test
    @DisplayName("Redis 삭제 실패 후 같은 jti 조회는 DB로 fallback한다")
    void replace_redisFailure_invalidatesLocalJti() {
        RefreshTokenRecord record = new RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                Instant.now().plusSeconds(60),
                null,
                "new-jti"
        );
        doThrow(new RedisConnectionFailureException("redis down"))
                .when(redisTemplate)
                .delete("refresh-token:sessions:old-jti");
        given(dbRefreshTokenStore.findByJti("old-jti")).willReturn(Optional.of(record));

        refreshTokenStore.replace("old-jti", "new-jti", Instant.now());
        Optional<RefreshTokenRecord> result = refreshTokenStore.findByJti("old-jti");

        assertThat(result).contains(record);
        verify(dbRefreshTokenStore).findByJti("old-jti");
    }
}
