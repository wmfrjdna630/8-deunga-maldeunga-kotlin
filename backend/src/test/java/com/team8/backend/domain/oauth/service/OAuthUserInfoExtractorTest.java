package com.team8.backend.domain.oauth.service;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthUserInfoExtractorTest {

    private final OAuthUserInfoExtractor extractor = new OAuthUserInfoExtractor();

    @Test
    @DisplayName("Google principal을 공통 OAuth 사용자 정보로 변환한다")
    void googlePrincipalMapsToOAuthUserInfo() {
        OAuth2User user = oauth2User("sub", Map.of(
                "sub", "google-id",
                "email", "google@example.com"
        ));

        OAuthUserInfo userInfo = extractor.extract("google", user);

        assertThat(userInfo.provider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(userInfo.oauthId()).isEqualTo("google-id");
        assertThat(userInfo.email()).isEqualTo("google@example.com");
    }

    @Test
    @DisplayName("Naver principal을 공통 OAuth 사용자 정보로 변환한다")
    void naverPrincipalMapsToOAuthUserInfo() {
        OAuth2User user = oauth2User("response", Map.of(
                "response", Map.of(
                        "id", "naver-id",
                        "email", "naver@example.com"
                )
        ));

        OAuthUserInfo userInfo = extractor.extract("naver", user);

        assertThat(userInfo.provider()).isEqualTo(OAuthProvider.NAVER);
        assertThat(userInfo.oauthId()).isEqualTo("naver-id");
        assertThat(userInfo.email()).isEqualTo("naver@example.com");
    }

    private OAuth2User oauth2User(String nameAttributeKey, Map<String, Object> attributes) {
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                attributes,
                nameAttributeKey
        );
    }
}
