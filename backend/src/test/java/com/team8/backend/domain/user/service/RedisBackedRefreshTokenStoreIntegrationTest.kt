package com.team8.backend.domain.user.service

import java.time.Instant
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers
import org.mockito.BDDMockito
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.data.redis.connection.RedisStandaloneConfiguration
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.utility.DockerImageName

@Testcontainers
@ExtendWith(MockitoExtension::class)
internal class RedisBackedRefreshTokenStoreIntegrationTest {
    @Mock
    private lateinit var dbRefreshTokenStore: DbRefreshTokenStore

    private lateinit var redisTemplate: StringRedisTemplate
    private lateinit var connectionFactory: LettuceConnectionFactory
    private lateinit var refreshTokenStore: RedisBackedRefreshTokenStore

    @BeforeEach
    fun setUp() {
        val configuration =
            RedisStandaloneConfiguration(
                redis.host,
                redis.getMappedPort(6379),
            )
        connectionFactory = LettuceConnectionFactory(configuration)
        connectionFactory.afterPropertiesSet()

        redisTemplate = StringRedisTemplate(connectionFactory)
        redisTemplate.afterPropertiesSet()
        redisTemplate.connectionFactory!!
            .connection
            .serverCommands()
            .flushAll()

        refreshTokenStore = RedisBackedRefreshTokenStore(dbRefreshTokenStore, redisTemplate)
    }

    @Test
    @DisplayName("DB 조회 결과를 Redis에 TTL과 함께 캐시하고 다음 조회는 Redis에서 반환한다")
    fun findByJti_cacheMiss_cachesWithTtlThenHitsRedis() {
        val record =
            RefreshTokenRecord(
                1L,
                "jti",
                "token-hash",
                Instant.ofEpochMilli(System.currentTimeMillis() + 60000),
                null,
                null,
            )
        BDDMockito.given(dbRefreshTokenStore.findByJti("jti")).willReturn(record)

        val firstResult = refreshTokenStore.findByJti("jti")
        val secondResult = refreshTokenStore.findByJti("jti")

        Assertions.assertThat(firstResult).isEqualTo(record)
        Assertions.assertThat(secondResult).isEqualTo(record)
        Assertions.assertThat(redisTemplate.getExpire("refresh-token:sessions:jti")).isPositive()
        Mockito.verify(dbRefreshTokenStore).findByJti("jti")
    }

    @Test
    @DisplayName("replace는 Redis 키를 삭제하고 이후 조회는 DB로 fallback한다")
    fun replace_deletesRedisKeyAndFallsBackToDb() {
        val activeRecord =
            RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                Instant.ofEpochMilli(System.currentTimeMillis() + 60000),
                null,
                null,
            )
        val replacedRecord =
            RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                activeRecord.expiresAt,
                null,
                "new-jti",
            )
        BDDMockito
            .given(dbRefreshTokenStore.findByJti("old-jti"))
            .willReturn(activeRecord)
            .willReturn(replacedRecord)

        Assertions.assertThat(refreshTokenStore.findByJti("old-jti")).isEqualTo(activeRecord)
        Assertions.assertThat(redisTemplate.hasKey("refresh-token:sessions:old-jti")).isTrue()

        refreshTokenStore.replace("old-jti", "new-jti", Instant.now())
        val result = refreshTokenStore.findByJti("old-jti")

        Assertions.assertThat(redisTemplate.hasKey("refresh-token:sessions:old-jti")).isFalse()
        Assertions.assertThat(result).isEqualTo(replacedRecord)
        Mockito.verify(dbRefreshTokenStore).replace(
            ArgumentMatchers.eq("old-jti") ?: "old-jti",
            ArgumentMatchers.eq("new-jti") ?: "new-jti",
            ArgumentMatchers.any(
                Instant::class.java,
            ) ?: Instant.EPOCH,
        )
    }

    companion object {
        private val REDIS_IMAGE: DockerImageName = DockerImageName.parse("redis:7-alpine")

        @Container
        private val redis: GenericContainer<*> =
            GenericContainer(REDIS_IMAGE)
                .withExposedPorts(6379)
    }
}
