package com.team8.backend.domain.oauth.service

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import com.team8.backend.domain.oauth.entity.OAuthAccount
import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository
import com.team8.backend.domain.user.dto.response.TokenPair
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.domain.user.service.RefreshTokenMetadata
import com.team8.backend.domain.user.service.UserService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import java.util.function.Supplier

@Service
class OAuthService(
    private val oauthAccountRepository: OAuthAccountRepository,
    private val userRepository: UserRepository,
    private val userService: UserService,
    private val passwordEncoder: PasswordEncoder,
) {
    @Transactional
    fun loginOrCreate(
        userInfo: OAuthUserInfo,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        val account = oauthAccountRepository.findByProviderAndOauthId(userInfo.provider, userInfo.oauthId)

        if (account != null) {
            return userService.issueTokens(
                account.user,
                metadata,
            )
        }

        return createUserAndLogin(userInfo, metadata)
    }

    @Transactional
    fun link(
        userInfo: OAuthUserInfo,
        userId: Long,
    ) {
        val provider = userInfo.provider
        oauthAccountRepository.findByProviderAndOauthId(provider, userInfo.oauthId)

        if (oauthAccountRepository.findByProviderAndOauthId(provider, userInfo.oauthId) != null) {
            throw CustomException(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED)
        }

        if (oauthAccountRepository.existsByUser_UserIdAndProvider(userId, provider)) {
            throw CustomException(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED)
        }

        val user =
            userRepository
                .findById(userId)
                .orElseThrow(Supplier { CustomException(ErrorCode.USER_NOT_FOUND) })
        oauthAccountRepository.save(
            OAuthAccount.link(
                provider,
                userInfo.oauthId,
                userInfo.email,
                user,
            ),
        )
    }

    private fun createUserAndLogin(
        userInfo: OAuthUserInfo,
        metadata: RefreshTokenMetadata,
    ): TokenPair {
        if (userInfo.email != null && userRepository.existsByEmail(userInfo.email)) {
            throw CustomException(ErrorCode.OAUTH_EMAIL_CONFLICT)
        }

        val encodedPassword =
            passwordEncoder.encode(UUID.randomUUID().toString())
                ?: throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)

        val email = userInfo.email ?: placeholderEmail(userInfo.provider, userInfo.oauthId)
        val user =
            User.createOAuth(
                email,
                encodedPassword,
                autoNickname(),
            )
        val savedUser = userRepository.save(user)
        oauthAccountRepository.save(
            OAuthAccount.link(
                userInfo.provider,
                userInfo.oauthId,
                userInfo.email,
                savedUser,
            ),
        )

        return userService.issueTokens(savedUser, metadata)
    }

    private fun autoNickname(): String =
        "사용자_" +
            UUID
                .randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8)

    private fun placeholderEmail(
        provider: OAuthProvider,
        oauthId: String,
    ): String {
        val sanitizedOauthId = oauthId.lowercase().replace("[^a-z0-9._-]".toRegex(), "_")
        return provider.pathName() + "_" + sanitizedOauthId + "@oauth.local"
    }
}
