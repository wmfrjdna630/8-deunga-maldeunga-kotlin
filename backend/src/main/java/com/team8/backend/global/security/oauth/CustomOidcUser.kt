package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import org.springframework.security.oauth2.core.oidc.OidcIdToken
import org.springframework.security.oauth2.core.oidc.OidcUserInfo
import org.springframework.security.oauth2.core.oidc.user.OidcUser

class CustomOidcUser(
    private val delegate: OidcUser,
    oauthUserInfo: OAuthUserInfo,
    status: OAuthLoginStatus
) : CustomOAuth2User(
        delegate, oauthUserInfo, status
    ), OidcUser {
    override fun getClaims(): MutableMap<String, Any> {
        return delegate.getClaims()
    }

    override fun getUserInfo(): OidcUserInfo {
        return delegate.getUserInfo()
    }

    override fun getIdToken(): OidcIdToken {
        return delegate.getIdToken()
    }
}
