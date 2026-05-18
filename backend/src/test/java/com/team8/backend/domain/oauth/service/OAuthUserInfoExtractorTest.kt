package com.team8.backend.domain.oauth.service

import com.team8.backend.domain.oauth.entity.OAuthProvider
import java.util.List
import java.util.Map
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.core.user.DefaultOAuth2User
import org.springframework.security.oauth2.core.user.OAuth2User

internal class OAuthUserInfoExtractorTest {
    private val extractor = OAuthUserInfoExtractor()

    @Test
    @DisplayName("Google principal을 공통 OAuth 사용자 정보로 변환한다")
    fun googlePrincipalMapsToOAuthUserInfo() {
        val user =
            oauth2User(
                "sub",
                Map.of<String?, Any?>(
                    "sub",
                    "google-id",
                    "email",
                    "google@example.com",
                ),
            )

        val userInfo = extractor.extract("google", user)

        Assertions.assertThat<OAuthProvider>(userInfo.provider).isEqualTo(OAuthProvider.GOOGLE)
        Assertions.assertThat(userInfo.oauthId).isEqualTo("google-id")
        Assertions.assertThat(userInfo.email).isEqualTo("google@example.com")
    }

    @Test
    @DisplayName("Naver principal을 공통 OAuth 사용자 정보로 변환한다")
    fun naverPrincipalMapsToOAuthUserInfo() {
        val user =
            oauth2User(
                "response",
                Map.of<String?, Any?>(
                    "response",
                    Map.of<String?, String?>(
                        "id",
                        "naver-id",
                        "email",
                        "naver@example.com",
                    ),
                ),
            )

        val userInfo = extractor.extract("naver", user)

        Assertions.assertThat<OAuthProvider>(userInfo.provider).isEqualTo(OAuthProvider.NAVER)
        Assertions.assertThat(userInfo.oauthId).isEqualTo("naver-id")
        Assertions.assertThat(userInfo.email).isEqualTo("naver@example.com")
    }

    private fun oauth2User(
        nameAttributeKey: String?,
        attributes: MutableMap<String?, Any?>,
    ): OAuth2User =
        DefaultOAuth2User(
            List.of(SimpleGrantedAuthority("ROLE_USER")),
            attributes,
            nameAttributeKey,
        )
}
