package com.team8.backend.domain.oauth.service;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import com.team8.backend.domain.oauth.entity.OAuthAccount;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.domain.user.service.RefreshTokenMetadata;
import com.team8.backend.domain.user.service.UserService;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OAuthServiceTest {

    @Mock private OAuthAccountRepository oauthAccountRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private OAuthService oauthService;

    private final RefreshTokenMetadata metadata = new RefreshTokenMetadata(null, null);

    @Test
    @DisplayName("기존 OAuth 계정은 provider와 oauth id로 로그인한다")
    void callback_existingOAuthAccount_logsIn() {
        OAuthUserInfo userInfo = new OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "google@example.com");
        User user = User.create("google@example.com", "pw", "구글유저", null);
        OAuthAccount account = OAuthAccount.link(OAuthProvider.GOOGLE, "google-id", userInfo.email(), user);
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.GOOGLE, "google-id"))
                .willReturn(Optional.of(account));
        given(userService.issueTokens(user, metadata)).willReturn(new TokenPair("access", "refresh"));

        TokenPair result = oauthService.loginOrCreate(userInfo, metadata);

        assertThat(result.accessToken()).isEqualTo("access");
    }

    @Test
    @DisplayName("OAuth 이메일과 같은 기존 회원이 있으면 자동 연동하지 않고 충돌 처리한다")
    void callback_emailConflict_throwsException() {
        OAuthUserInfo userInfo = new OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "same@example.com");
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.GOOGLE, "google-id"))
                .willReturn(Optional.empty());
        given(userRepository.existsByEmail("same@example.com")).willReturn(true);

        assertThatThrownBy(() -> oauthService.loginOrCreate(userInfo, metadata))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.OAUTH_EMAIL_CONFLICT);
    }

    @Test
    @DisplayName("새 OAuth 계정은 사용자와 OAuth 계정을 생성하고 로그인한다")
    void callback_newOAuthAccount_createsUserAndLogsIn() {
        OAuthUserInfo userInfo = new OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "new@example.com");
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.GOOGLE, "google-id"))
                .willReturn(Optional.empty());
        given(userRepository.existsByEmail("new@example.com")).willReturn(false);
        given(passwordEncoder.encode(any())).willReturn("encoded-password");
        given(userRepository.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));
        given(userService.issueTokens(any(User.class), any(RefreshTokenMetadata.class)))
                .willReturn(new TokenPair("access", "refresh"));

        TokenPair result = oauthService.loginOrCreate(userInfo, metadata);

        assertThat(result.accessToken()).isEqualTo("access");
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getNickname()).startsWith("사용자_");
        assertThat(userCaptor.getValue().getNickname()).hasSize("사용자_".length() + 8);
        verify(oauthAccountRepository).save(any(OAuthAccount.class));
    }

    @Test
    @DisplayName("명시적 연동은 현재 사용자에게 OAuth 계정을 추가한다")
    void callback_linkMode_linksOAuthAccount() {
        OAuthUserInfo userInfo = new OAuthUserInfo(OAuthProvider.NAVER, "naver-id", "naver@example.com");
        User user = User.create("local@example.com", "pw", "기존유저", null);
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.NAVER, "naver-id"))
                .willReturn(Optional.empty());
        given(oauthAccountRepository.existsByUser_UserIdAndProvider(1L, OAuthProvider.NAVER)).willReturn(false);
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        oauthService.link(userInfo, 1L);

        ArgumentCaptor<OAuthAccount> accountCaptor = ArgumentCaptor.forClass(OAuthAccount.class);
        verify(oauthAccountRepository).save(accountCaptor.capture());
        assertThat(accountCaptor.getValue().getUser()).isSameAs(user);
    }

    @Test
    @DisplayName("이미 다른 사용자에게 연동된 OAuth 계정은 연동할 수 없다")
    void callback_linkMode_alreadyLinked_throwsException() {
        OAuthUserInfo userInfo = new OAuthUserInfo(OAuthProvider.NAVER, "naver-id", "naver@example.com");
        User otherUser = User.create("other@example.com", "pw", "다른유저", null);
        OAuthAccount account = OAuthAccount.link(OAuthProvider.NAVER, "naver-id", userInfo.email(), otherUser);
        given(oauthAccountRepository.findByProviderAndOauthId(OAuthProvider.NAVER, "naver-id"))
                .willReturn(Optional.of(account));

        assertThatThrownBy(() -> oauthService.link(userInfo, 1L))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED);
    }

}
