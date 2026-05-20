package com.team8.backend.global.security.anonymousToken

import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.Duration
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service

@Service
class AnonymousRateLimitService(
    private val redisTemplate: StringRedisTemplate,
    private val rateLimitProperties: RateLimitProperties,
) {
    // 익명 식별자당 익명 세션 생성 제한 검증
    fun validateCreation(anonymousId: String) {
        val key = "anon:create:$anonymousId"

        val count =
            redisTemplate
                .opsForValue()
                .increment(key) ?: 0

        // 첫 요청이면 TTL 설정
        if (count == 1L) {
            redisTemplate.expire(key, Duration.ofHours(1))
        }

        // 1시간 동안 n개 초과 생성 시 차단
        if (count > rateLimitProperties.maxSseConnection) {
            throw CustomException(ErrorCode.ANONYMOUS_REQUEST_LIMIT_EXCEEDED)
        }
    }
}
