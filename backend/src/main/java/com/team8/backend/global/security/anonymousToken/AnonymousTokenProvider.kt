package com.team8.backend.global.security.anonymousToken

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.SignatureAlgorithm
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Component
class AnonymousTokenProvider(
    @Value("\${custom.jwt.secretPattern}")
    private val secretPattern: String,
) {
    // JWT 서명용 Secret Key
    private val secretKey: SecretKey = Keys.hmacShaKeyFor(secretPattern.toByteArray(StandardCharsets.UTF_8))

    // 토큰 만료 시간 (14일)
    private val expirationMs =
        1000L * 60 * 60 * 24 * 14

    // 익명 사용자 JWT 생성
    fun createAnonymousToken(): String {
        val now = Date()

        return Jwts
            .builder()
            .subject("anonymous")
            .claim(
                "anonymousId",
                UUID.randomUUID().toString(),
            ).issuedAt(now)
            .expiration(
                Date(now.time + expirationMs),
            ).signWith(secretKey)
            .compact()
    }

    // 토큰에서 anonymousId 추출
    fun getAnonymousId(token: String): String =
        Jwts
            .parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .payload["anonymousId"] as String

    // 토큰 유효성 검증
    fun validate(token: String): Boolean =
        try {
            Jwts
                .parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)

            true
        } catch (e: Exception) {
            false
        }
}
