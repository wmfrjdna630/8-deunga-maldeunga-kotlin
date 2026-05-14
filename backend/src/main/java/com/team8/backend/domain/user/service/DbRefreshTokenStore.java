package com.team8.backend.domain.user.service;

import com.team8.backend.domain.user.entity.RefreshTokenSession;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class DbRefreshTokenStore implements RefreshTokenStore {

    private final RefreshTokenSessionRepository refreshTokenSessionRepository;
    private final UserRepository userRepository;

    @Override
    public void save(Long userId, String jti, String tokenHash, Instant expiresAt, RefreshTokenMetadata metadata) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
        refreshTokenSessionRepository.save(RefreshTokenSession.create(
                user,
                jti,
                tokenHash,
                expiresAt,
                metadata.userAgent(),
                metadata.ipAddress()
        ));
    }

    @Override
    public Optional<RefreshTokenRecord> findByJti(String jti) {
        return refreshTokenSessionRepository.findByJti(jti)
                .map(RefreshTokenRecord::from);
    }

    @Override
    public void markUsed(String jti, Instant usedAt) {
        refreshTokenSessionRepository.findByJti(jti)
                .ifPresent(session -> session.markUsed(usedAt));
    }

    @Override
    public void replace(String oldJti, String newJti, Instant replacedAt) {
        refreshTokenSessionRepository.findByJti(oldJti)
                .ifPresent(session -> session.replace(newJti, replacedAt));
    }

    @Override
    public void revoke(String jti, Instant revokedAt) {
        refreshTokenSessionRepository.findByJti(jti)
                .ifPresent(session -> session.revoke(revokedAt));
    }

    @Override
    public void revokeTokenFamily(String jti, Instant revokedAt) {
        String currentJti = jti;
        while (currentJti != null) {
            Optional<RefreshTokenSession> session = refreshTokenSessionRepository.findByJti(currentJti);
            if (session.isEmpty()) {
                return;
            }

            RefreshTokenSession refreshTokenSession = session.get();
            refreshTokenSession.revoke(revokedAt);
            currentJti = refreshTokenSession.getReplacedByJti();
        }
    }
}
