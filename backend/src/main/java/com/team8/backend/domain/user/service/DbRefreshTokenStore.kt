package com.team8.backend.domain.user.service

import com.team8.backend.domain.user.entity.RefreshTokenSession
import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.function.Consumer
import java.util.function.Supplier

@Component
class DbRefreshTokenStore(
    private val refreshTokenSessionRepository: RefreshTokenSessionRepository,
    private val userRepository: UserRepository
) : RefreshTokenStore {

    override fun save(
        userId: Long,
        jti: String,
        tokenHash: String,
        expiresAt: Instant,
        metadata: RefreshTokenMetadata
    ) {
        val user = userRepository.findById(userId)
            .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })
        refreshTokenSessionRepository.save(
            RefreshTokenSession.create(
                user,
                jti,
                tokenHash,
                expiresAt,
                metadata.userAgent,
                metadata.ipAddress
            )
        )
    }

    override fun findByJti(jti: String): RefreshTokenRecord? {
        val refreshToken = refreshTokenSessionRepository.findByJti(jti)
        if (refreshToken.isEmpty) {
            return null
        }
        return RefreshTokenRecord.from(refreshToken.get())
    }

    override fun markUsed(jti: String, usedAt: Instant) {
        refreshTokenSessionRepository.findByJti(jti)
            .ifPresent(Consumer { session: RefreshTokenSession? -> session!!.markUsed(usedAt) })
    }

    override fun replace(oldJti: String, newJti: String, replacedAt: Instant) {
        refreshTokenSessionRepository.findByJti(oldJti)
            .ifPresent(Consumer { session: RefreshTokenSession? -> session!!.replace(newJti, replacedAt) })
    }

    override fun revoke(jti: String, revokedAt: Instant) {
        refreshTokenSessionRepository.findByJti(jti)
            .ifPresent(Consumer { session: RefreshTokenSession? -> session!!.revoke(revokedAt) })
    }

    override fun revokeTokenFamily(jti: String, revokedAt: Instant) {
        var currentJti: String? = jti
        while (currentJti != null) {
            val session = refreshTokenSessionRepository.findByJti(currentJti)
            if (session.isEmpty) {
                return
            }

            val refreshTokenSession = session.get()
            refreshTokenSession.revoke(revokedAt)
            currentJti = refreshTokenSession.replacedByJti
        }
    }
}
