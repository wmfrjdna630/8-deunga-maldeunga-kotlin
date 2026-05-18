package com.team8.backend.domain.user.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(
    name = "refresh_token_sessions",
    indexes = [
        Index(
            name = "idx_refresh_token_sessions_jti",
            columnList = "jti",
            unique = true,
        ), Index(name = "idx_refresh_token_sessions_user_id", columnList = "user_id"),
    ],
)
class RefreshTokenSession private constructor(
    user: User,
    jti: String,
    tokenHash: String,
    expiresAt: Instant,
    userAgent: String?,
    ipAddress: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refresh_token_session_id")
    var id: Long? = null
        protected set

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User = user
        protected set

    @Column(nullable = false, unique = true, length = 64)
    var jti: String = jti
        protected set

    @Column(name = "token_hash", nullable = false, length = 64)
    var tokenHash: String = tokenHash
        protected set

    @Column(name = "expires_at", nullable = false)
    var expiresAt: Instant = expiresAt
        protected set

    @Column(name = "revoked_at")
    var revokedAt: Instant? = null
        protected set

    @Column(name = "replaced_by_jti", length = 64)
    var replacedByJti: String? = null
        protected set

    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now()
        protected set

    @Column(name = "last_used_at")
    var lastUsedAt: Instant? = null
        protected set

    @Column(name = "user_agent", length = 512)
    var userAgent: String? = userAgent
        protected set

    @Column(name = "ip_address", length = 64)
    var ipAddress: String? = ipAddress
        protected set

    fun isActive(
        tokenHash: String?,
        now: Instant,
    ): Boolean =
        revokedAt == null &&
            replacedByJti == null &&
            expiresAt!!.isAfter(now) &&
            this.tokenHash == tokenHash

    fun isExpired(now: Instant): Boolean = !expiresAt!!.isAfter(now)

    fun markUsed(usedAt: Instant?) {
        this.lastUsedAt = usedAt
    }

    fun replace(
        newJti: String?,
        replacedAt: Instant?,
    ) {
        this.replacedByJti = newJti
        this.lastUsedAt = replacedAt
    }

    fun revoke(revokedAt: Instant?) {
        if (this.revokedAt == null) {
            this.revokedAt = revokedAt
        }
    }

    companion object {
        fun create(
            user: User,
            jti: String,
            tokenHash: String,
            expiresAt: Instant,
            userAgent: String?,
            ipAddress: String?,
        ): RefreshTokenSession = RefreshTokenSession(user, jti, tokenHash, expiresAt, userAgent, ipAddress)
    }
}
