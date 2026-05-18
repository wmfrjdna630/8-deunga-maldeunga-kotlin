package com.team8.backend.domain.user.service

import java.time.Instant

interface RefreshTokenStore {
    fun save(
        userId: Long,
        jti: String,
        tokenHash: String,
        expiresAt: Instant,
        metadata: RefreshTokenMetadata,
    )

    fun findByJti(jti: String): RefreshTokenRecord?

    fun markUsed(
        jti: String,
        usedAt: Instant,
    )

    fun replace(
        oldJti: String,
        newJti: String,
        replacedAt: Instant,
    )

    fun revoke(
        jti: String,
        revokedAt: Instant,
    )

    fun revokeTokenFamily(
        jti: String,
        revokedAt: Instant,
    )
}
