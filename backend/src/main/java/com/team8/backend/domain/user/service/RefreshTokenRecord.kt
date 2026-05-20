package com.team8.backend.domain.user.service

import com.team8.backend.domain.user.entity.RefreshTokenSession
import java.time.Instant

data class RefreshTokenRecord(
    val userId: Long,
    val jti: String,
    val tokenHash: String,
    val expiresAt: Instant,
    val revokedAt: Instant?,
    val replacedByJti: String?,
) {
    fun isActive(
        tokenHash: String,
        now: Instant,
    ): Boolean =
        revokedAt == null &&
            replacedByJti == null &&
            expiresAt.isAfter(now) &&
            this.tokenHash == tokenHash

    val isReusedOrRevoked: Boolean
        get() = revokedAt != null || replacedByJti != null

    companion object {
        @JvmStatic
        fun from(session: RefreshTokenSession): RefreshTokenRecord =
            RefreshTokenRecord(
                session.user.userId!!,
                session.jti,
                session.tokenHash,
                session.expiresAt,
                session.revokedAt,
                session.replacedByJti,
            )
    }
}
