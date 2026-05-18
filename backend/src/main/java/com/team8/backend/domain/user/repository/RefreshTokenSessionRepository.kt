package com.team8.backend.domain.user.repository

import com.team8.backend.domain.user.entity.RefreshTokenSession
import jakarta.persistence.LockModeType
import java.time.Instant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock

interface RefreshTokenSessionRepository : JpaRepository<RefreshTokenSession, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByJti(jti: String): RefreshTokenSession?

    fun deleteByExpiresAtBefore(now: Instant): Long
}
