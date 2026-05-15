package com.team8.backend.domain.user.dto.request

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@JvmRecord
data class UserMeUpdateRequest(
    @field:NotBlank(message = "닉네임은 필수입니다.")
    @field:Size(max = 50, message = "닉네임은 50자를 초과할 수 없습니다.")
    @JvmField val nickname: String,

    @field:Size(max = 255, message = "주소는 255자를 초과할 수 없습니다.")
    @JvmField val address: String?
)
