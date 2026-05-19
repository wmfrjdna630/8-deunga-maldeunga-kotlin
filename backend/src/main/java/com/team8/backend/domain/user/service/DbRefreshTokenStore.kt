package com.team8.backend.domain.user.service

import com.team8.backend.domain.user.entity.RefreshTokenSession
import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.Instant
import java.util.function.Supplier
import org.springframework.stereotype.Component

@Component
class DbRefreshTokenStore(
    private val refreshTokenSessionRepository: RefreshTokenSessionRepository,
    private val userRepository: UserRepository,
) : RefreshTokenStore {
    override fun save(
        userId: Long,
        jti: String,
        tokenHash: String,
        expiresAt: Instant,
        metadata: RefreshTokenMetadata,
    ) {
        val user =
            userRepository
                .findById(userId)
                .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })
        refreshTokenSessionRepository.save(
            RefreshTokenSession.create(
                user,
                jti,
                tokenHash,
                expiresAt,
                metadata.userAgent,
                metadata.ipAddress,
            ),
        )
    }

    override fun findByJti(jti: String): RefreshTokenRecord? {
        val refreshToken = refreshTokenSessionRepository.findByJti(jti) ?: return null
        return RefreshTokenRecord.from(refreshToken)
    }

    override fun markUsed(
        jti: String,
        usedAt: Instant,
    ) {
        refreshTokenSessionRepository.findByJti(jti)?.markUsed(usedAt)
    }

    override fun replace(
        oldJti: String,
        newJti: String,
        replacedAt: Instant,
    ) {
        refreshTokenSessionRepository.findByJti(oldJti)?.replace(newJti, replacedAt)
    }

    override fun revoke(
        jti: String,
        revokedAt: Instant,
    ) {
        refreshTokenSessionRepository.findByJti(jti)?.revoke(revokedAt)
    }

    override fun revokeTokenFamily(
        jti: String,
        revokedAt: Instant,
    ) {
        var currentJti: String? = jti
        while (currentJti != null) {
            val session = refreshTokenSessionRepository.findByJti(currentJti) ?: return

            session.revoke(revokedAt)
            currentJti = session.replacedByJti
        }
    }
}
