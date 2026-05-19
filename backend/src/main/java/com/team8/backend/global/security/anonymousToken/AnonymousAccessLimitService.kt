package com.team8.backend.global.security.anonymousToken

import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.Duration
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service

@Service
class AnonymousAccessLimitService(
    private val redisTemplate: StringRedisTemplate,
    private val rateLimitProperties: RateLimitProperties,
) {
    // anonymousId 기준 요청 제한
    fun validateRequest(anonymousId: String) {
        val key = "anon:request:$anonymousId"

        val count =
            redisTemplate
                .opsForValue()
                .increment(key) ?: 0

        if (count == 1L) {
            redisTemplate.expire(key, Duration.ofMinutes(1))
        }

        if (count > rateLimitProperties.maxRequestPerMinute) {
            throw CustomException(ErrorCode.ANONYMOUS_TOKEN_CREATION_LIMIT_EXCEEDED)
        }
    }

    // SSE 연결 수 증가
    fun increaseSseConnection(anonymousId: String) {
        val key = "anon:sse:$anonymousId"

        val count =
            redisTemplate
                .opsForValue()
                .increment(key) ?: 0

        if (count == 1L) {
            redisTemplate.expire(key, Duration.ofHours(1))
        }

        if (count > rateLimitProperties.maxSseConnection) {
            decreaseSseConnection(anonymousId)

            throw CustomException(ErrorCode.ANONYMOUS_SSE_CONNECTION_LIMIT_EXCEEDED)
        }
    }

    // SSE 연결 수 감소
    fun decreaseSseConnection(anonymousId: String) {
        val key = "anon:sse:$anonymousId"

        redisTemplate
            .opsForValue()
            .decrement(key)
    }
}
