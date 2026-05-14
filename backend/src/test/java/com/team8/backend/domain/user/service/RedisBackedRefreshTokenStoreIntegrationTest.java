package com.team8.backend.domain.user.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@Testcontainers
@ExtendWith(MockitoExtension.class)
class RedisBackedRefreshTokenStoreIntegrationTest {

    private static final DockerImageName REDIS_IMAGE = DockerImageName.parse("redis:7-alpine");

    @Container
    private static final GenericContainer<?> redis = new GenericContainer<>(REDIS_IMAGE)
            .withExposedPorts(6379);

    @Mock private DbRefreshTokenStore dbRefreshTokenStore;

    private StringRedisTemplate redisTemplate;
    private LettuceConnectionFactory connectionFactory;
    private RedisBackedRefreshTokenStore refreshTokenStore;

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration configuration = new RedisStandaloneConfiguration(
                redis.getHost(),
                redis.getMappedPort(6379)
        );
        connectionFactory = new LettuceConnectionFactory(configuration);
        connectionFactory.afterPropertiesSet();

        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.afterPropertiesSet();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();

        refreshTokenStore = new RedisBackedRefreshTokenStore(dbRefreshTokenStore, redisTemplate);
    }

    @Test
    @DisplayName("DB 조회 결과를 Redis에 TTL과 함께 캐시하고 다음 조회는 Redis에서 반환한다")
    void findByJti_cacheMiss_cachesWithTtlThenHitsRedis() {
        RefreshTokenRecord record = new RefreshTokenRecord(
                1L,
                "jti",
                "token-hash",
                Instant.ofEpochMilli(System.currentTimeMillis() + 60_000),
                null,
                null
        );
        given(dbRefreshTokenStore.findByJti("jti")).willReturn(Optional.of(record));

        Optional<RefreshTokenRecord> firstResult = refreshTokenStore.findByJti("jti");
        Optional<RefreshTokenRecord> secondResult = refreshTokenStore.findByJti("jti");

        assertThat(firstResult).contains(record);
        assertThat(secondResult).contains(record);
        assertThat(redisTemplate.getExpire("refresh-token:sessions:jti")).isPositive();
        verify(dbRefreshTokenStore).findByJti("jti");
    }

    @Test
    @DisplayName("replace는 Redis 키를 삭제하고 이후 조회는 DB로 fallback한다")
    void replace_deletesRedisKeyAndFallsBackToDb() {
        RefreshTokenRecord activeRecord = new RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                Instant.ofEpochMilli(System.currentTimeMillis() + 60_000),
                null,
                null
        );
        RefreshTokenRecord replacedRecord = new RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                activeRecord.expiresAt(),
                null,
                "new-jti"
        );
        given(dbRefreshTokenStore.findByJti("old-jti"))
                .willReturn(Optional.of(activeRecord))
                .willReturn(Optional.of(replacedRecord));

        assertThat(refreshTokenStore.findByJti("old-jti")).contains(activeRecord);
        assertThat(redisTemplate.hasKey("refresh-token:sessions:old-jti")).isTrue();

        refreshTokenStore.replace("old-jti", "new-jti", Instant.now());
        Optional<RefreshTokenRecord> result = refreshTokenStore.findByJti("old-jti");

        assertThat(redisTemplate.hasKey("refresh-token:sessions:old-jti")).isFalse();
        assertThat(result).contains(replacedRecord);
        verify(dbRefreshTokenStore).replace(org.mockito.ArgumentMatchers.eq("old-jti"), org.mockito.ArgumentMatchers.eq("new-jti"), any(Instant.class));
    }
}
