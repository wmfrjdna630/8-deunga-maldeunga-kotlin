package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.entity.OAuthAccount
import com.team8.backend.domain.oauth.entity.OAuthAccount.Companion.link
import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository
import com.team8.backend.domain.oauth.service.OAuthUserInfoExtractor
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import java.util.List
import java.util.Map
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.BDDMockito
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.core.user.DefaultOAuth2User
import org.springframework.security.oauth2.core.user.OAuth2User

@ExtendWith(MockitoExtension::class)
internal class CustomOAuth2UserServiceTest {
    @Mock
    private val oauthAccountRepository: OAuthAccountRepository? = null

    @Mock
    private val userRepository: UserRepository? = null

    @Test
    @DisplayName("provider profile을 정규화하고 연동 가능 상태를 담는다")
    fun resolve_newOAuthAccount() {
        val service = service()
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
        BDDMockito
            .given<OAuthAccount?>(
                oauthAccountRepository!!.findByProviderAndOauthId(
                    OAuthProvider.GOOGLE,
                    "google-id",
                ),
            ).willReturn(null)
        BDDMockito.given(userRepository!!.existsByEmail("google@example.com")).willReturn(false)

        val result = service.resolve("google", user)

        Assertions.assertThat(result.oauthUserInfo.provider).isEqualTo(OAuthProvider.GOOGLE)
        Assertions.assertThat(result.oauthUserInfo.oauthId).isEqualTo("google-id")
        Assertions.assertThat(result.oauthUserInfo.email).isEqualTo("google@example.com")
        Assertions.assertThat(result.status).isEqualTo(OAuthLoginStatus.READY)
    }

    @Test
    @DisplayName("provider와 oauth id가 이미 있으면 연동 가능 상태를 담는다")
    fun resolve_existingOAuthAccount() {
        val service = service()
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
        val linkedUser = create("naver@example.com", "pw", "사용자", null)
        val account = link(OAuthProvider.NAVER, "naver-id", "naver@example.com", linkedUser)
        BDDMockito
            .given<OAuthAccount?>(
                oauthAccountRepository!!.findByProviderAndOauthId(
                    OAuthProvider.NAVER,
                    "naver-id",
                ),
            ).willReturn(account)

        val result = service.resolve("naver", user)

        Assertions.assertThat(result.status).isEqualTo(OAuthLoginStatus.READY)
    }

    @Test
    @DisplayName("OAuth 계정은 없고 이메일이 기존 회원과 같으면 이메일 충돌 상태를 담는다")
    fun resolve_emailConflict() {
        val service = service()
        val user =
            oauth2User(
                "response",
                Map.of<String?, Any?>(
                    "response",
                    Map.of<String?, String?>(
                        "id",
                        "naver-id",
                        "email",
                        "same@example.com",
                    ),
                ),
            )
        BDDMockito
            .given<OAuthAccount?>(
                oauthAccountRepository!!.findByProviderAndOauthId(
                    OAuthProvider.NAVER,
                    "naver-id",
                ),
            ).willReturn(null)
        BDDMockito.given(userRepository!!.existsByEmail("same@example.com")).willReturn(true)

        val result = service.resolve("naver", user)

        Assertions.assertThat(result.oauthUserInfo.email).isEqualTo("same@example.com")
        Assertions.assertThat(result.status).isEqualTo(OAuthLoginStatus.EMAIL_CONFLICT)
    }

    private fun service(): CustomOAuth2UserService =
        CustomOAuth2UserService(
            OAuthUserInfoExtractor(),
            oauthAccountRepository!!,
            userRepository!!,
        )

    private fun oauth2User(
        nameAttributeKey: String?,
        attributes: MutableMap<String?, Any?>,
    ): OAuth2User =
        DefaultOAuth2User(
            List.of<SimpleGrantedAuthority?>(SimpleGrantedAuthority("ROLE_USER")),
            attributes,
            nameAttributeKey,
        )
}
