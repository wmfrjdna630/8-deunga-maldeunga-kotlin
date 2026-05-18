package com.team8.backend.domain.oauth.service

import com.team8.backend.domain.oauth.dto.OAuthUserInfo
import com.team8.backend.domain.oauth.entity.OAuthAccount
import com.team8.backend.domain.oauth.entity.OAuthAccount.Companion.link
import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository
import com.team8.backend.domain.user.dto.response.TokenPair
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.domain.user.service.RefreshTokenMetadata
import com.team8.backend.domain.user.service.UserService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.util.Optional
import org.assertj.core.api.Assertions
import org.assertj.core.api.ThrowableAssert
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers
import org.mockito.BDDMockito
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.invocation.InvocationOnMock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.stubbing.Answer
import org.springframework.security.crypto.password.PasswordEncoder

@ExtendWith(MockitoExtension::class)
internal class OAuthServiceTest {
    @Mock
    private lateinit var oauthAccountRepository: OAuthAccountRepository

    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var userService: UserService

    @Mock
    private lateinit var passwordEncoder: PasswordEncoder

    @InjectMocks
    private lateinit var oauthService: OAuthService

    private val metadata = RefreshTokenMetadata(null, null)

    @Test
    @DisplayName("기존 OAuth 계정은 provider와 oauth id로 로그인한다")
    fun callback_existingOAuthAccount_logsIn() {
        val userInfo = OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "google@example.com")
        val user = create("google@example.com", "pw", "구글유저", null)
        val account = link(OAuthProvider.GOOGLE, "google-id", userInfo.email, user)
        BDDMockito
            .given(
                oauthAccountRepository.findByProviderAndOauthId(
                    OAuthProvider.GOOGLE,
                    "google-id",
                ),
            ).willReturn(account)
        BDDMockito
            .given<TokenPair>(userService.issueTokens(user, metadata))
            .willReturn(TokenPair("access", "refresh"))

        val result = oauthService.loginOrCreate(userInfo, metadata)

        Assertions.assertThat(result.accessToken).isEqualTo("access")
    }

    @Test
    @DisplayName("OAuth 이메일과 같은 기존 회원이 있으면 자동 연동하지 않고 충돌 처리한다")
    fun callback_emailConflict_throwsException() {
        val userInfo = OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "same@example.com")
        BDDMockito
            .given(
                oauthAccountRepository.findByProviderAndOauthId(
                    OAuthProvider.GOOGLE,
                    "google-id",
                ),
            ).willReturn(null)
        BDDMockito.given(userRepository.existsByEmail("same@example.com")).willReturn(true)

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    oauthService.loginOrCreate(
                        userInfo,
                        metadata,
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.OAUTH_EMAIL_CONFLICT)
    }

    @Test
    @DisplayName("새 OAuth 계정은 사용자와 OAuth 계정을 생성하고 로그인한다")
    fun callback_newOAuthAccount_createsUserAndLogsIn() {
        val userInfo = OAuthUserInfo(OAuthProvider.GOOGLE, "google-id", "new@example.com")
        BDDMockito
            .given(
                oauthAccountRepository.findByProviderAndOauthId(
                    OAuthProvider.GOOGLE,
                    "google-id",
                ),
            ).willReturn(null)
        BDDMockito.given(userRepository.existsByEmail("new@example.com")).willReturn(false)
        BDDMockito
            .given(passwordEncoder.encode(ArgumentMatchers.any<CharSequence?>()))
            .willReturn("encoded-password")
        BDDMockito
            .given(userRepository.save(ArgumentMatchers.any(User::class.java)))
            .willAnswer(Answer { invocation: InvocationOnMock? -> invocation!!.getArgument<Any?>(0) })
        BDDMockito
            .given<TokenPair>(
                userService.issueTokens(
                    ArgumentMatchers.any(User::class.java) ?: User.create("test@example.com", "pw", "nick", null),
                    ArgumentMatchers.any(RefreshTokenMetadata::class.java) ?: RefreshTokenMetadata(null, null),
                ),
            ).willReturn(TokenPair("access", "refresh"))

        val result = oauthService.loginOrCreate(userInfo, metadata)

        Assertions.assertThat(result.accessToken).isEqualTo("access")
        val userCaptor = ArgumentCaptor.forClass(User::class.java)
        Mockito.verify(userRepository).save(userCaptor.capture())
        Assertions.assertThat(userCaptor.getValue()!!.nickname).startsWith("사용자_")
        Assertions.assertThat(userCaptor.getValue()!!.nickname).hasSize("사용자_".length + 8)
        Mockito
            .verify(oauthAccountRepository)
            .save(ArgumentMatchers.any(OAuthAccount::class.java))
    }

    @Test
    @DisplayName("명시적 연동은 현재 사용자에게 OAuth 계정을 추가한다")
    fun callback_linkMode_linksOAuthAccount() {
        val userInfo = OAuthUserInfo(OAuthProvider.NAVER, "naver-id", "naver@example.com")
        val user = create("local@example.com", "pw", "기존유저", null)
        BDDMockito
            .given(
                oauthAccountRepository.findByProviderAndOauthId(
                    OAuthProvider.NAVER,
                    "naver-id",
                ),
            ).willReturn(null)
        BDDMockito
            .given(oauthAccountRepository.existsByUser_UserIdAndProvider(1L, OAuthProvider.NAVER))
            .willReturn(false)
        BDDMockito.given<Optional<User>?>(userRepository.findById(1L)).willReturn(Optional.of<User>(user))

        oauthService.link(userInfo, 1L)

        val accountCaptor = ArgumentCaptor.forClass(OAuthAccount::class.java)
        Mockito.verify(oauthAccountRepository).save(accountCaptor.capture())
        Assertions.assertThat<User>(accountCaptor.getValue()!!.user).isSameAs(user)
    }

    @Test
    @DisplayName("이미 다른 사용자에게 연동된 OAuth 계정은 연동할 수 없다")
    fun callback_linkMode_alreadyLinked_throwsException() {
        val userInfo = OAuthUserInfo(OAuthProvider.NAVER, "naver-id", "naver@example.com")
        val otherUser = create("other@example.com", "pw", "다른유저", null)
        val account = link(OAuthProvider.NAVER, "naver-id", userInfo.email, otherUser)
        BDDMockito
            .given(
                oauthAccountRepository.findByProviderAndOauthId(
                    OAuthProvider.NAVER,
                    "naver-id",
                ),
            ).willReturn(account)

        Assertions
            .assertThatThrownBy(ThrowableAssert.ThrowingCallable { oauthService.link(userInfo, 1L) })
            .isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED)
    }
}
