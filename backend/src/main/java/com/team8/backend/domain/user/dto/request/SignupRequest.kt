package com.team8.backend.domain.user.dto.request

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

@JvmRecord
data class SignupRequest(
    @field:Email
    @field:NotBlank
    @JvmField
    val email: String,

    @field:NotBlank
    @JvmField
    val password: String,

    @field:NotBlank
    @JvmField
    val nickname: String,

    @JvmField
    val address: String?
)
