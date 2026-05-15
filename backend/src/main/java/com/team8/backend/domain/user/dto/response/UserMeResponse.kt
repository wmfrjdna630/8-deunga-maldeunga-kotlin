package com.team8.backend.domain.user.dto.response

import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.entity.UserRole
import java.time.LocalDateTime
import java.util.stream.Collectors

@JvmRecord
data class UserMeResponse(
    val userId: Long,
    @JvmField val email: String,
    @JvmField val nickname: String,
    @JvmField val address: String?,
    val permissions: MutableList<String>,
    val role: UserRole,
    val createdAt: LocalDateTime
) {
    companion object {
        @JvmStatic
        fun from(user: User): UserMeResponse {
            return UserMeResponse(
                user.getUserId(),
                user.getEmail(),
                user.getNickname(),
                user.getAddress(),
                user.getPermissions().stream().map<String?> { obj: UserPermission? -> obj!!.name }
                    .collect(Collectors.toList()),
                user.getRole(),
                user.getCreatedAt()
            )
        }
    }
}
