package com.team8.backend.global.security.anonymousToken
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class RateLimitProperties(
    @Value("\${sse.max-request-per-minute}")
    val maxRequestPerMinute: Int,
    @Value("\${sse.max-sse-connection}")
    val maxSseConnection: Int,
)
