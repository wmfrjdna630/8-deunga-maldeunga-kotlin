package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository
import com.team8.backend.domain.oauth.service.OAuthUserInfoExtractor
import com.team8.backend.domain.user.repository.UserRepository
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.core.oidc.user.OidcUser
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CustomOAuth2UserService(
    private val oauthUserInfoExtractor: OAuthUserInfoExtractor,
    private val oauthAccountRepository: OAuthAccountRepository,
    private val userRepository: UserRepository,
) : OAuth2UserService<OAuth2UserRequest, OAuth2User> {
    private val delegate = DefaultOAuth2UserService()
    private val oidcDelegate = OidcUserService()

    @Transactional(readOnly = true)
    @Throws(OAuth2AuthenticationException::class)
    override fun loadUser(userRequest: OAuth2UserRequest): OAuth2User {
        val user = delegate.loadUser(userRequest)
        val registrationId = userRequest.clientRegistration.registrationId
        return resolve(registrationId, user)
    }

    @Transactional(readOnly = true)
    @Throws(OAuth2AuthenticationException::class)
    fun loadOidcUser(userRequest: OidcUserRequest): OidcUser {
        val user = oidcDelegate.loadUser(userRequest)
        val registrationId = userRequest.clientRegistration.registrationId
        val userInfo = userInfo(registrationId, user)
        return CustomOidcUser(user, userInfo, status(userInfo))
    }

    @Transactional(readOnly = true)
    fun resolve(
        registrationId: String,
        user: OAuth2User,
    ): CustomOAuth2User {
        val userInfo = userInfo(registrationId, user)
        return CustomOAuth2User(user, userInfo, status(userInfo))
    }

    private fun userInfo(
        registrationId: String,
        user: OAuth2User,
    ): OAuthUserInfo = oauthUserInfoExtractor.extract(registrationId, user)

    private fun status(userInfo: OAuthUserInfo): OAuthLoginStatus {
        if (oauthAccountRepository.findByProviderAndOauthId(userInfo.provider, userInfo.oauthId) != null) {
            return OAuthLoginStatus.READY
        }
        if (userInfo.email != null && userRepository.existsByEmail(userInfo.email)) {
            return OAuthLoginStatus.EMAIL_CONFLICT
        }
        return OAuthLoginStatus.READY
    }
}
