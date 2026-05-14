package com.team8.backend.domain.user.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

@Entity
@Table(
        name = "refresh_token_sessions",
        indexes = {
                @Index(name = "idx_refresh_token_sessions_jti", columnList = "jti", unique = true),
                @Index(name = "idx_refresh_token_sessions_user_id", columnList = "user_id")
        }
)
@Getter
public class RefreshTokenSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "refresh_token_session_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 64)
    private String jti;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "replaced_by_jti", length = 64)
    private String replacedByJti;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "user_agent", length = 512)
    private String userAgent;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    protected RefreshTokenSession() {
    }

    private RefreshTokenSession(
            User user,
            String jti,
            String tokenHash,
            Instant expiresAt,
            String userAgent,
            String ipAddress
    ) {
        this.user = user;
        this.jti = jti;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.userAgent = userAgent;
        this.ipAddress = ipAddress;
        this.createdAt = Instant.now();
    }

    public static RefreshTokenSession create(
            User user,
            String jti,
            String tokenHash,
            Instant expiresAt,
            String userAgent,
            String ipAddress
    ) {
        return new RefreshTokenSession(user, jti, tokenHash, expiresAt, userAgent, ipAddress);
    }

    public boolean isActive(String tokenHash, Instant now) {
        return revokedAt == null
                && replacedByJti == null
                && expiresAt.isAfter(now)
                && this.tokenHash.equals(tokenHash);
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void markUsed(Instant usedAt) {
        this.lastUsedAt = usedAt;
    }

    public void replace(String newJti, Instant replacedAt) {
        this.replacedByJti = newJti;
        this.lastUsedAt = replacedAt;
    }

    public void revoke(Instant revokedAt) {
        if (this.revokedAt == null) {
            this.revokedAt = revokedAt;
        }
    }
}
