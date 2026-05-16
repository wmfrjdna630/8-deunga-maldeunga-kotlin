package com.team8.backend.domain.user.repository

import com.team8.backend.domain.user.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface UserRepository : JpaRepository<User, Long> {
    fun findByEmail(username: String): User?

    fun existsByEmail(email: String): Boolean
}
