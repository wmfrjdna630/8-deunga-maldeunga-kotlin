package com.team8.backend.domain.membership.dto.response

@JvmRecord
data class MembershipApplyResponse(
    val applicationId: Long?,
    val message: String?,
) {
    companion object {
        @JvmStatic
        fun of(applicationId: Long?): MembershipApplyResponse =
            MembershipApplyResponse(applicationId, "블루체크 신청이 완료되었습니다.")
    }
}
