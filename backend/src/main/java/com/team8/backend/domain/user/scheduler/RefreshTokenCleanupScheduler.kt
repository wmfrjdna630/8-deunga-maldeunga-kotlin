package com.team8.backend.domain.user.scheduler

import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Component
class RefreshTokenCleanupScheduler(
    private val refreshTokenSessionRepository: RefreshTokenSessionRepository
) {

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    fun deleteExpiredRefreshTokenSessions() {
        refreshTokenSessionRepository.deleteByExpiresAtBefore(Instant.now())
    }
}
