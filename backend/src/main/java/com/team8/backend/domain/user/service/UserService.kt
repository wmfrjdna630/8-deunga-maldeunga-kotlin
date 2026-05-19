package com.team8.backend.domain.user.service

import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest
import com.team8.backend.domain.user.dto.response.TokenPair
import com.team8.backend.domain.user.dto.response.UserMeResponse
import com.team8.backend.domain.user.dto.response.UserMeResponse.Companion.from
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.global.security.JwtProvider
import java.time.Instant
import java.util.function.Supplier
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.AuthenticationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val authenticationManager: AuthenticationManager,
    private val jwtProvider: JwtProvider,
    private val refreshTokenStore: RefreshTokenStore,
    private val refreshTokenHasher: RefreshTokenHasher,
) {
    @Transactional
    fun join(
        email: String,
        password: String,
        nickname: String,
        address: String?,
    ): User {
        val u = userRepository.findByEmail(email)
        if (userRepository.findByEmail(email) != null) {
            throw CustomException(ErrorCode.DUPLICATE_EMAIL)
        }
        val encodedPassword =
            passwordEncoder.encode(password)
                ?: throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
        val user = User.create(email, encodedPassword, nickname, address)
        return userRepository.save(user)
    }

    @Transactional
    fun login(
        email: String,
        password: String,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        val authToken =
            UsernamePasswordAuthenticationToken(email, password)
        val authentication: Authentication
        try {
            authentication = authenticationManager.authenticate(authToken)
        } catch (_: AuthenticationException) {
            throw CustomException(ErrorCode.INVALID_CREDENTIAL)
        }
        val accessToken = jwtProvider.generateToken(authentication)
        val refreshToken = jwtProvider.generateRefreshToken(authentication)
        saveRefreshToken(authentication, refreshToken, metadata)
        return TokenPair(accessToken, refreshToken)
    }

    @Transactional
    fun issueTokens(
        user: User,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        val userDetails = CustomUserDetails(user)
        val authentication: Authentication =
            UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.authorities,
            )
        val accessToken = jwtProvider.generateToken(authentication)
        val refreshToken = jwtProvider.generateRefreshToken(authentication)
        saveRefreshToken(authentication, refreshToken, metadata)
        return TokenPair(accessToken, refreshToken)
    }

    @Transactional
    fun refresh(
        refreshToken: String,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        if (!jwtProvider.validateToken(refreshToken)) {
            throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)
        }

        val currentJti = jwtProvider.getTokenId(refreshToken)
        val currentTokenHash = refreshTokenHasher.hash(refreshToken)
        val now = Instant.now()
        val currentSession =
            refreshTokenStore.findByJti(currentJti) ?: throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)

        if (!currentSession.isActive(currentTokenHash, now)) {
            if (currentSession.isReusedOrRevoked) {
                refreshTokenStore.revokeTokenFamily(currentJti, now)
                throw CustomException(ErrorCode.REUSED_REFRESH_TOKEN)
            }
            throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)
        }

        val authentication = jwtProvider.getAuthentication(refreshToken)
        val newAccessToken = jwtProvider.generateToken(authentication)
        val newRefreshToken = jwtProvider.generateRefreshToken(authentication)
        val newJti = saveRefreshToken(authentication, newRefreshToken, metadata)

        refreshTokenStore.replace(currentJti, newJti, now)
        refreshTokenStore.markUsed(currentJti, now)

        return TokenPair(newAccessToken, newRefreshToken)
    }

    @Transactional
    fun logout(refreshToken: String?) {
        if (refreshToken == null || !jwtProvider.validateToken(refreshToken)) {
            return
        }
        refreshTokenStore.revoke(jwtProvider.getTokenId(refreshToken), Instant.now())
    }

    @Transactional(readOnly = true)
    fun getMe(userDetails: CustomUserDetails): User =
        userRepository
            .findById(userDetails.userId)
            .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })

    @Transactional
    fun updateMyInfo(
        userDetails: CustomUserDetails,
        request: UserMeUpdateRequest,
    ): UserMeResponse {
        val user =
            userRepository
                .findById(userDetails.userId)
                .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })

        user.updateProfile(request.nickname, request.address)

        return from(user)
    }

    // 주문 과정에서 기본 배송지로 저장 시 업데이트
    @Transactional
    fun updateDefaultAddress(
        userId: Long,
        newAddress: String,
    ) {
        val user =
            userRepository
                .findById(userId)
                .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })
        user.updateProfile(user.nickname, newAddress)
    }

    private fun saveRefreshToken(
        authentication: Authentication,
        refreshToken: String,
        metadata: RefreshTokenMetadata,
    ): String {
        val principal =
            authentication.principal as CustomUserDetails? ?: throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
        val jti = jwtProvider.getTokenId(refreshToken)
        refreshTokenStore.save(
            principal.userId,
            jti,
            refreshTokenHasher.hash(refreshToken),
            jwtProvider.getExpiration(refreshToken),
            metadata,
        )
        return jti
    }
}
