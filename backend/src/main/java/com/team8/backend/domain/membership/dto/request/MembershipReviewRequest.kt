package com.team8.backend.domain.membership.dto.request

import com.team8.backend.domain.membership.entity.MembershipStatus
import jakarta.validation.constraints.NotNull

@JvmRecord
data class MembershipReviewRequest(
    @field:NotNull(message = "처리 상태는 필수입니다.")
    val status: MembershipStatus?,
    val reason: String?,
)
