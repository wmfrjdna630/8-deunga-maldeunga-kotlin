package com.team8.backend.domain.user.service;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenStore {

    void save(Long userId, String jti, String tokenHash, Instant expiresAt, RefreshTokenMetadata metadata);

    Optional<RefreshTokenRecord> findByJti(String jti);

    void markUsed(String jti, Instant usedAt);

    void replace(String oldJti, String newJti, Instant replacedAt);

    void revoke(String jti, Instant revokedAt);

    void revokeTokenFamily(String jti, Instant revokedAt);
}
