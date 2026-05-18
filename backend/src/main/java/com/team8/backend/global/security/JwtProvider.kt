package com.team8.backend.global.security

import com.team8.backend.domain.user.entity.UserRole
import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Component
class JwtProvider(
    @Value("\${custom.jwt.secretPattern}") secretPattern: String,
    @Value("\${custom.jwt.expireSeconds}") expireSeconds: Long,
    @Value("\${custom.jwt.refreshExpireSeconds}") refreshExpireSeconds: Long,
) {
    private val secretKey: SecretKey = Keys.hmacShaKeyFor(secretPattern.toByteArray(StandardCharsets.UTF_8))
    private val expireMillis: Long = expireSeconds * 1000L
    private val refreshExpireMillis: Long = refreshExpireSeconds * 1000L

    fun generateToken(authentication: Authentication): String {
        val principal = authentication.principal as CustomUserDetails?
        val now = System.currentTimeMillis()
        return Jwts
            .builder()
            .subject(principal!!.userId.toString())
            .claim("email", principal.username)
            .claim(
                "role",
                principal.authorities
                    .iterator()
                    .next()
                    .authority,
            ).claim("nickname", principal.nickname)
            .issuedAt(Date(now))
            .expiration(Date(now + expireMillis))
            .signWith(secretKey)
            .compact()
    }

    fun generateRefreshToken(authentication: Authentication): String {
        val principal = authentication.principal as CustomUserDetails?
        val now = System.currentTimeMillis()
        return Jwts
            .builder()
            .subject(principal!!.userId.toString())
            .id(UUID.randomUUID().toString())
            .claim("email", principal.username)
            .claim(
                "role",
                principal.authorities
                    .iterator()
                    .next()
                    .authority,
            ).claim("nickname", principal.nickname)
            .issuedAt(Date(now))
            .expiration(Date(now + refreshExpireMillis))
            .signWith(secretKey)
            .compact()
    }

    fun generateOAuthLinkToken(
        provider: String,
        userId: Long,
        expireSeconds: Long,
    ): String {
        val now = System.currentTimeMillis()
        return Jwts
            .builder()
            .subject(userId.toString())
            .claim("purpose", "oauth_link")
            .claim("provider", provider)
            .issuedAt(Date(now))
            .expiration(Date(now + expireSeconds * 1000L))
            .signWith(secretKey)
            .compact()
    }

    fun validateToken(token: String): Boolean {
        try {
            Jwts
                .parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
            return true
        } catch (e: JwtException) {
            return false
        } catch (e: IllegalArgumentException) {
            return false
        }
    }

    fun getAuthentication(token: String): Authentication {
        val claims =
            Jwts
                .parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()

        val userId = claims.subject.toLong()
        val email = claims.get("email", String::class.java)
        val role = UserRole.valueOf(claims.get("role", String::class.java))
        val nickname = claims.get("nickname", String::class.java)

        val userDetails = CustomUserDetails(userId, email, role, nickname)
        return UsernamePasswordAuthenticationToken(userDetails, null, userDetails.authorities)
    }

    fun getTokenId(token: String): String = getClaims(token).id

    fun getExpiration(token: String): Instant {
        val expiration = getClaims(token).expiration
        return expiration.toInstant()
    }

    fun getClaim(
        token: String,
        claimName: String,
    ): String = getClaims(token).get(claimName, String::class.java)

    fun getSubjectAsLong(token: String): Long = getClaims(token).subject.toLong()

    private fun getClaims(token: String): Claims =
        Jwts
            .parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .getPayload()
}
