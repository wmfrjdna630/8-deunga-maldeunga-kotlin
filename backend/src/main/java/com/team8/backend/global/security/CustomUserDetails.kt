package com.team8.backend.global.security

import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserRole
import org.jspecify.annotations.NullMarked
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails

class CustomUserDetails : UserDetails {
    val userId: Long
    val email: String
    private val password: String?
    val role: UserRole
    val nickname: String?

    constructor(user: User) {
        this.userId = user.userId!!
        this.email = user.email
        this.password = user.password
        this.role = user.role
        this.nickname = user.nickname
    }

    constructor(userId: Long, email: String, role: UserRole, nickname: String?) {
        this.userId = userId
        this.email = email
        this.password = null
        this.role = role
        this.nickname = nickname
    }

    @NullMarked
    override fun getAuthorities(): Collection<GrantedAuthority> {
        return listOf(SimpleGrantedAuthority(role.name))
    }

    override fun getPassword(): String? {
        return password
    }

    @NullMarked
    override fun getUsername(): String {
        return email
    }
}
