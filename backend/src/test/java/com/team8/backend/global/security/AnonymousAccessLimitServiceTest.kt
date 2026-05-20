package com.team8.backend.global.security

import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.anonymousToken.AnonymousAccessLimitService
import com.team8.backend.global.security.anonymousToken.RateLimitProperties
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations

class AnonymousAccessLimitServiceTest {
    private val redisTemplate = mock<StringRedisTemplate>()
    private val valueOperations = mock<ValueOperations<String, String>>()
    private val rateLimitProperties =
        RateLimitProperties(
            maxRequestPerMinute = 100,
            maxSseConnection = 3,
            maxTokenCreation = 20,
        )

    private val service =
        AnonymousAccessLimitService(
            redisTemplate,
            rateLimitProperties,
        )

    @Test
    @DisplayName("요청 제한 이하이면 통과")
    fun validate_request_success() {
        whenever(redisTemplate.opsForValue())
            .thenReturn(valueOperations)

        whenever(valueOperations.increment("anon:request:test-id"))
            .thenReturn(1L)

        service.validateRequest("test-id")
    }

    @Test
    @DisplayName("1분 요청 수 초과 시 예외 발생")
    fun validate_request_fail() {
        whenever(redisTemplate.opsForValue())
            .thenReturn(valueOperations)

        whenever(valueOperations.increment("anon:request:test-id"))
            .thenReturn(101L)

        assertThatThrownBy {
            service.validateRequest("test-id")
        }.isInstanceOf(RuntimeException::class.java)
            .hasMessage(ErrorCode.ANONYMOUS_TOKEN_CREATION_LIMIT_EXCEEDED.message)
    }

    @Test
    @DisplayName("SSE 연결 제한 이하이면 통과")
    fun increase_sse_connection_success() {
        whenever(redisTemplate.opsForValue())
            .thenReturn(valueOperations)

        whenever(valueOperations.increment("anon:sse:test-id"))
            .thenReturn(1L)

        service.increaseSseConnection("test-id")
    }

    @Test
    @DisplayName("SSE 연결 수 초과 시 예외 발생")
    fun increase_sse_connection_fail() {
        whenever(redisTemplate.opsForValue())
            .thenReturn(valueOperations)

        whenever(valueOperations.increment("anon:sse:test-id"))
            .thenReturn(4L)

        assertThatThrownBy {
            service.increaseSseConnection("test-id")
        }.isInstanceOf(RuntimeException::class.java)
            .hasMessage(ErrorCode.SSE_CONNECTION_LIMIT_EXCEEDED.message)
    }

    @Test
    @DisplayName("SSE 연결 감소 호출 성공")
    fun decrease_sse_connection_success() {
        whenever(redisTemplate.opsForValue())
            .thenReturn(valueOperations)

        service.decreaseSseConnection("test-id")
    }
}
