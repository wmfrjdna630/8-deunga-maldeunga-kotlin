package com.team8.backend.domain.user.service;

import com.team8.backend.domain.user.entity.RefreshTokenSession;

import java.time.Instant;

public record RefreshTokenRecord(
        Long userId,
        String jti,
        String tokenHash,
        Instant expiresAt,
        Instant revokedAt,
        String replacedByJti
) {

    public static RefreshTokenRecord from(RefreshTokenSession session) {
        return new RefreshTokenRecord(
                session.getUser().getUserId(),
                session.getJti(),
                session.getTokenHash(),
                session.getExpiresAt(),
                session.getRevokedAt(),
                session.getReplacedByJti()
        );
    }

    public boolean isActive(String tokenHash, Instant now) {
        return revokedAt == null
                && replacedByJti == null
                && expiresAt.isAfter(now)
                && this.tokenHash.equals(tokenHash);
    }

    public boolean isReusedOrRevoked() {
        return revokedAt != null || replacedByJti != null;
    }
}
