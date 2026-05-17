package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.oauth2.core.user.OAuth2User

open class CustomOAuth2User(
    private val delegate: OAuth2User,
    val oauthUserInfo: OAuthUserInfo,
    val status: OAuthLoginStatus
) : OAuth2User {

    override fun getAttributes(): MutableMap<String, Any> {
        return delegate.attributes
    }

    override fun getAuthorities(): Collection<GrantedAuthority> {
        return delegate.authorities
    }

    override fun getName(): String {
        return delegate.name
    }
}
