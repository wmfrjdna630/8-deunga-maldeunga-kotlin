package com.team8.backend.global.security.anonymousToken
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class RateLimitProperties(
    @param:Value("\${sse.max-request-per-minute:100}")
    val maxRequestPerMinute: Int,
    @param:Value("\${sse.max-sse-connection:3}")
    val maxSseConnection: Int,
    @param:Value("\${sse.max-anontoken-per-hour:20}")
    val maxTokenCreation: Int,
)
