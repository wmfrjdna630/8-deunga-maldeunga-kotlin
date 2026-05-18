package com.team8.backend.global.security

import com.team8.backend.domain.user.repository.UserRepository
import org.jspecify.annotations.NullMarked
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.stereotype.Service

@Service
class CustomUserDetailsService(
    private val userRepository: UserRepository,
) : UserDetailsService {
    @NullMarked
    @Throws(UsernameNotFoundException::class)
    override fun loadUserByUsername(email: String): UserDetails {
        val user =
            userRepository.findByEmail(email)
                ?: throw UsernameNotFoundException("사용자를 찾을 수 없습니다: " + email)

        return CustomUserDetails(user)
    }
}
