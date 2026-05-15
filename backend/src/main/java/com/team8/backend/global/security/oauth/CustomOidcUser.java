package com.team8.backend.global.security.oauth;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Map;

public class CustomOidcUser extends CustomOAuth2User implements OidcUser {

    private final OidcUser delegate;

    public CustomOidcUser(OidcUser delegate, OAuthUserInfo oauthUserInfo, OAuthLoginStatus status) {
        super(delegate, oauthUserInfo, status);
        this.delegate = delegate;
    }

    @Override
    public Map<String, Object> getClaims() {
        return delegate.getClaims();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return delegate.getUserInfo();
    }

    @Override
    public OidcIdToken getIdToken() {
        return delegate.getIdToken();
    }
}
