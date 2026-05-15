package com.team8.backend.global.security.oauth;

import com.team8.backend.domain.oauth.entity.OAuthAccount;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository;
import com.team8.backend.domain.oauth.service.OAuthUserInfoExtractor;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class CustomOAuth2UserServiceTest {

    @Mock private OAuthAccountRepository oauthAccountRepository;
    @Mock private UserRepository userRepository;

    @Test
    @DisplayName("provider profile을 정규화하고 연동 가능 상태를 담는다")
    void resolve_newOAuthAccount() {
        CustomOAuth2UserService service = service();
        OAuth2User user = oauth2User("sub", Map.of(
                "sub", "google-id",
                "email", "google@example.com"
        ));
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.GOOGLE, "google-id"))
                .willReturn(Optional.empty());
        given(userRepository.existsByEmail("google@example.com")).willReturn(false);

        CustomOAuth2User result = service.resolve("google", user);

        assertThat(result.getOauthUserInfo().provider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(result.getOauthUserInfo().oauthId()).isEqualTo("google-id");
        assertThat(result.getOauthUserInfo().email()).isEqualTo("google@example.com");
        assertThat(result.getStatus()).isEqualTo(OAuthLoginStatus.READY);
    }

    @Test
    @DisplayName("provider와 oauth id가 이미 있으면 연동 가능 상태를 담는다")
    void resolve_existingOAuthAccount() {
        CustomOAuth2UserService service = service();
        OAuth2User user = oauth2User("response", Map.of(
                "response", Map.of(
                        "id", "naver-id",
                        "email", "naver@example.com"
                )
        ));
        User linkedUser = User.create("naver@example.com", "pw", "사용자", null);
        OAuthAccount account = OAuthAccount.link(OAuthProvider.NAVER, "naver-id", "naver@example.com", linkedUser);
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.NAVER, "naver-id"))
                .willReturn(Optional.of(account));

        CustomOAuth2User result = service.resolve("naver", user);

        assertThat(result.getStatus()).isEqualTo(OAuthLoginStatus.READY);
    }

    @Test
    @DisplayName("OAuth 계정은 없고 이메일이 기존 회원과 같으면 이메일 충돌 상태를 담는다")
    void resolve_emailConflict() {
        CustomOAuth2UserService service = service();
        OAuth2User user = oauth2User("response", Map.of(
                "response", Map.of(
                        "id", "naver-id",
                        "email", "same@example.com"
                )
        ));
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.NAVER, "naver-id"))
                .willReturn(Optional.empty());
        given(userRepository.existsByEmail("same@example.com")).willReturn(true);

        CustomOAuth2User result = service.resolve("naver", user);

        assertThat(result.getOauthUserInfo().email()).isEqualTo("same@example.com");
        assertThat(result.getStatus()).isEqualTo(OAuthLoginStatus.EMAIL_CONFLICT);
    }

    private CustomOAuth2UserService service() {
        return new CustomOAuth2UserService(
                new OAuthUserInfoExtractor(),
                oauthAccountRepository,
                userRepository
        );
    }

    private OAuth2User oauth2User(String nameAttributeKey, Map<String, Object> attributes) {
        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                attributes,
                nameAttributeKey
        );
    }
}
