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
import org.slf4j.LoggerFactory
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
    companion object {
        private val log = LoggerFactory.getLogger(this::class.java)
    }

    @Transactional
    fun join(
        email: String,
        password: String,
        nickname: String,
        address: String?,
    ): User {
        if (userRepository.existsByEmail(email)) {
            log.warn("회원가입 실패 - 중복 이메일: email={}", email)
            throw CustomException(ErrorCode.DUPLICATE_EMAIL)
        }
        val encodedPassword =
            passwordEncoder.encode(password)
                ?: run {
                    log.error("회원가입 실패 - 비밀번호 인코딩 결과 null: email={}", email)
                    throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
                }
        val user = User.create(email, encodedPassword, nickname, address)

        return userRepository
            .save(user)
            .also {
                log.info(
                    "회원가입 완료: userId={}, email={}",
                    it.userId,
                    it.email,
                )
            }
    }

    @Transactional
    fun login(
        email: String,
        password: String,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        val authToken =
            UsernamePasswordAuthenticationToken(email, password)

        val authentication =
            try {
                authenticationManager.authenticate(authToken)
            } catch (_: AuthenticationException) {
                log.warn(
                    "로그인 실패 - 인증 실패: email={}, ip={}",
                    email,
                    metadata.ipAddress,
                )
                throw CustomException(ErrorCode.INVALID_CREDENTIAL)
            }

        val accessToken = jwtProvider.generateToken(authentication)
        val refreshToken = jwtProvider.generateRefreshToken(authentication)

        saveRefreshToken(authentication, refreshToken, metadata)

        log.info(
            "로그인 성공: userId={}, email={}, ip={}",
            authentication.name,
            email,
            metadata.ipAddress,
        )

        return TokenPair(accessToken, refreshToken)
    }

    @Transactional
    fun issueTokens(
        user: User,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        val userDetails = CustomUserDetails(user)
        val authentication =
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
            log.warn(
                "토큰 재발급 실패 - refresh token 검증 실패: ip={}",
                metadata.ipAddress,
            )

            throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)
        }

        val currentJti = jwtProvider.getTokenId(refreshToken)
        val currentTokenHash = refreshTokenHasher.hash(refreshToken)
        val now = Instant.now()
        val currentSession =
            refreshTokenStore.findByJti(currentJti)
                ?: run {
                    log.warn(
                        "토큰 재발급 실패 - 세션 없음: jti={}, ip={}",
                        currentJti,
                        metadata.ipAddress,
                    )

                    throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)
                }

        if (!currentSession.isActive(currentTokenHash, now)) {
            if (currentSession.isReusedOrRevoked) {
                log.error(
                    "Refresh Token 재사용 감지: jti={}, userId={}, ip={}",
                    currentJti,
                    currentSession.userId,
                    metadata.ipAddress,
                )
                refreshTokenStore.revokeTokenFamily(currentJti, now)
                throw CustomException(ErrorCode.REUSED_REFRESH_TOKEN)
            }
            log.warn(
                "토큰 재발급 실패 - 비활성 토큰: jti={}, userId={}, ip={}",
                currentJti,
                currentSession.userId,
                metadata.ipAddress,
            )

            throw CustomException(ErrorCode.INVALID_REFRESH_TOKEN)
        }

        val authentication = jwtProvider.getAuthentication(refreshToken)
        val newAccessToken = jwtProvider.generateToken(authentication)
        val newRefreshToken = jwtProvider.generateRefreshToken(authentication)
        val newJti = saveRefreshToken(authentication, newRefreshToken, metadata)

        refreshTokenStore.replace(currentJti, newJti, now)
        refreshTokenStore.markUsed(currentJti, now)

        log.info(
            "토큰 재발급 성공: user={}, oldJti={}, newJti={}, ip={}",
            authentication.name,
            currentJti,
            newJti,
            metadata.ipAddress,
        )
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
            .orElseThrow { CustomException(ErrorCode.USER_NOT_FOUND) }

    @Transactional
    fun updateMyInfo(
        userDetails: CustomUserDetails,
        request: UserMeUpdateRequest,
    ): UserMeResponse {
        val user =
            userRepository
                .findById(userDetails.userId)
                .orElseThrow {
                    log.warn(
                        "내 정보 수정 실패 - 사용자 없음: userId={}",
                        userDetails.userId,
                    )
                    CustomException(ErrorCode.USER_NOT_FOUND)
                }

        user.updateProfile(request.nickname, request.address)

        log.info(
            "내 정보 수정 완료: userId={}",
            user.userId,
        )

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
                .orElseThrow {
                    log.warn(
                        "기본배송지 수정 실패 - 사용자 없음: userId={}",
                        userId,
                    )
                    CustomException(ErrorCode.USER_NOT_FOUND)
                }

        user.updateProfile(user.nickname, newAddress)

        log.info(
            "기본 배송지 수정 완료: userId={}",
            user.userId,
        )
    }

    private fun saveRefreshToken(
        authentication: Authentication,
        refreshToken: String,
        metadata: RefreshTokenMetadata,
    ): String {
        val principal =
            authentication.principal as CustomUserDetails?
                ?: run {
                    log.error(
                        "Refresh Token 저장 실패 - principal 타입 불일치: principalType={}",
                        authentication.principal?.javaClass?.name,
                    )
                    throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
                }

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
