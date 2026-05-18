package com.team8.backend.domain.user.dto.response

import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserRole
import java.time.LocalDateTime

data class UserMeResponse(
    val userId: Long,
    val email: String,
    val nickname: String,
    val address: String?,
    val permissions: List<String>,
    val role: UserRole,
    val createdAt: LocalDateTime
) {
    companion object {
        fun from(user: User): UserMeResponse {
            return UserMeResponse(
                requireNotNull(user.userId),
                user.email,
                user.nickname,
                user.address,
                user.permissions.map { it.name },
                user.role,
                user.createdAt
            )
        }
    }
}
