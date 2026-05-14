package com.team8.backend.domain.user.scheduler;

import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupScheduler {

    private final RefreshTokenSessionRepository refreshTokenSessionRepository;

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void deleteExpiredRefreshTokenSessions() {
        refreshTokenSessionRepository.deleteByExpiresAtBefore(Instant.now());
    }
}
