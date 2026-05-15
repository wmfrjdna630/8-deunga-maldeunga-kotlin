package com.team8.backend.domain.membership.dto.response

import com.team8.backend.domain.membership.entity.MembershipApplication
import com.team8.backend.domain.membership.entity.MembershipStatus
import java.time.LocalDateTime

@JvmRecord
data class MembershipApplicationSummaryResponse(
    val applicationId: Long?,
    val userId: Long?,
    val email: String?,
    val nickname: String?,
    val status: MembershipStatus?,
    val reason: String?,
    val requestedAt: LocalDateTime?,
    val reviewedAt: LocalDateTime?,
    val reviewedBy: Long?,
) {
    companion object {
        @JvmStatic
        fun from(application: MembershipApplication): MembershipApplicationSummaryResponse {
            val user = application.user

            return MembershipApplicationSummaryResponse(
                application.id,
                user.userId,
                user.email,
                user.nickname,
                application.status,
                application.reason,
                application.requestedAt,
                application.reviewedAt,
                application.reviewedBy,
            )
        }
    }
}
