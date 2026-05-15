package com.team8.backend.domain.user.dto.response

import com.team8.backend.domain.user.entity.User

@JvmRecord
data class UserResponse(val email: String, val nickname: String, val address: String) {
    companion object {
        fun from(user: User): UserResponse {
            return UserResponse(user.getEmail(), user.getNickname(), user.getAddress())
        }
    }
}
