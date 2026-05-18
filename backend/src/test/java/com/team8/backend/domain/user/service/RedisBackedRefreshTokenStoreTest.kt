package com.team8.backend.domain.user.service

import java.time.Duration
import java.time.Instant
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.data.redis.RedisConnectionFailureException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations

@ExtendWith(MockitoExtension::class)
internal class RedisBackedRefreshTokenStoreTest {
    @Mock
    private lateinit var dbRefreshTokenStore: DbRefreshTokenStore

    @Mock
    private lateinit var redisTemplate: StringRedisTemplate

    @Mock
    private lateinit var valueOperations: ValueOperations<String, String>

    private lateinit var refreshTokenStore: RedisBackedRefreshTokenStore

    @BeforeEach
    fun setUp() {
        refreshTokenStore = RedisBackedRefreshTokenStore(dbRefreshTokenStore, redisTemplate)
    }

    @Test
    @DisplayName("Redis 캐시가 있으면 DB를 조회하지 않는다")
    fun findByJti_cacheHit_doesNotCallDb() {
        val expiresAt = Instant.ofEpochMilli(System.currentTimeMillis() + 60000)
        val cachedValue = "1|jti|token-hash|" + expiresAt.toEpochMilli() + "|-|-"
        BDDMockito.given(redisTemplate.opsForValue()).willReturn(valueOperations)
        BDDMockito.given(valueOperations.get("refresh-token:sessions:jti")).willReturn(cachedValue)

        val result = refreshTokenStore.findByJti("jti")

        Assertions.assertThat(result).isNotNull()
        Assertions.assertThat(result!!.userId).isEqualTo(1L)
        Assertions.assertThat(result.jti).isEqualTo("jti")
        Assertions.assertThat(result.tokenHash).isEqualTo("token-hash")
        Assertions.assertThat(result.expiresAt).isEqualTo(expiresAt)
        Mockito
            .verify(dbRefreshTokenStore, Mockito.never())
            .findByJti(ArgumentMatchers.anyString())
    }

    @Test
    @DisplayName("Redis 캐시가 없으면 DB 조회 후 Redis에 캐시한다")
    fun findByJti_cacheMiss_fallbackToDbAndCache() {
        val expiresAt = Instant.now().plusSeconds(60)
        val record = RefreshTokenRecord(1L, "jti", "token-hash", expiresAt, null, null)
        BDDMockito.given(redisTemplate.opsForValue()).willReturn(valueOperations)
        BDDMockito.given(valueOperations.get("refresh-token:sessions:jti")).willReturn(null)
        BDDMockito
            .given(dbRefreshTokenStore.findByJti("jti"))
            .willReturn(record)

        val result = refreshTokenStore.findByJti("jti")

        Assertions.assertThat(result).isEqualTo(record)
        Mockito.verify(valueOperations).set(
            anyString() ?: "",
            anyString() ?: "",
            any(Duration::class.java) ?: Duration.ZERO,
        )
    }

    @Test
    @DisplayName("Redis 조회 실패 시 DB로 fallback한다")
    fun findByJti_redisFailure_fallbackToDb() {
        val record =
            RefreshTokenRecord(
                1L,
                "jti",
                "token-hash",
                Instant.now().plusSeconds(60),
                null,
                null,
            )
        BDDMockito
            .given<ValueOperations<String?, String?>?>(redisTemplate.opsForValue())
            .willThrow(RedisConnectionFailureException("redis down"))
        BDDMockito
            .given(dbRefreshTokenStore.findByJti("jti"))
            .willReturn(record)

        val result = refreshTokenStore.findByJti("jti")

        Assertions.assertThat(result).isEqualTo(record)
    }

    @Test
    @DisplayName("교체 시 DB를 먼저 갱신하고 Redis 캐시를 무효화한다")
    fun replace_updatesDbAndInvalidatesRedis() {
        refreshTokenStore.replace("old-jti", "new-jti", Instant.now())

        Mockito.verify(dbRefreshTokenStore).replace(
            ArgumentMatchers.anyString() ?: "",
            ArgumentMatchers.anyString() ?: "",
            ArgumentMatchers.any(
                Instant::class.java,
            ) ?: Instant.EPOCH,
        )
        Mockito.verify(redisTemplate).delete("refresh-token:sessions:old-jti")
    }

    @Test
    @DisplayName("Redis 삭제 실패 후 같은 jti 조회는 DB로 fallback한다")
    fun replace_redisFailure_invalidatesLocalJti() {
        val record =
            RefreshTokenRecord(
                1L,
                "old-jti",
                "token-hash",
                Instant.now().plusSeconds(60),
                null,
                "new-jti",
            )
        Mockito
            .doThrow(RedisConnectionFailureException("redis down"))
            .`when`(redisTemplate)
            .delete("refresh-token:sessions:old-jti")
        BDDMockito.given(dbRefreshTokenStore.findByJti("old-jti")).willReturn(record)

        refreshTokenStore.replace("old-jti", "new-jti", Instant.now())
        val result = refreshTokenStore.findByJti("old-jti")

        Assertions.assertThat(result).isEqualTo(record)
        Mockito.verify(dbRefreshTokenStore).findByJti("old-jti")
    }
}
