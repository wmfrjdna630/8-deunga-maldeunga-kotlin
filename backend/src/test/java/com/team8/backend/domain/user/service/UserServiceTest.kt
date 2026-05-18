package com.team8.backend.domain.user.service

import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.global.security.JwtProvider
import java.time.Instant
import java.time.LocalDateTime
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
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.util.ReflectionTestUtils

@ExtendWith(MockitoExtension::class)
internal class UserServiceTest {
    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var passwordEncoder: PasswordEncoder

    @Mock
    private lateinit var authenticationManager: AuthenticationManager

    @Mock
    private lateinit var jwtProvider: JwtProvider

    @Mock
    private lateinit var refreshTokenStore: RefreshTokenStore

    @Mock
    private lateinit var refreshTokenHasher: RefreshTokenHasher

    @InjectMocks
    private lateinit var userService: UserService

    @Test
    @DisplayName("회원가입 성공")
    fun join_success() {
        BDDMockito.given<User>(userRepository.findByEmail(ArgumentMatchers.anyString())).willReturn(null)
        BDDMockito.given(passwordEncoder.encode(ArgumentMatchers.anyString())).willReturn("encodedPassword")
        BDDMockito
            .given(userRepository.save(ArgumentMatchers.any(User::class.java)))
            .willReturn(create("test@example.com", "encodedPassword", "테스터", null))

        userService.join("test@example.com", "password", "테스터", null)

        Mockito.verify(userRepository).save(ArgumentMatchers.any(User::class.java))
    }

    @Test
    @DisplayName("회원가입 시 비밀번호를 암호화해서 저장한다")
    fun join_encodesPasswordBeforeSave() {
        BDDMockito.given(userRepository.findByEmail(ArgumentMatchers.anyString())).willReturn(null)
        BDDMockito.given(passwordEncoder.encode("password")).willReturn("encodedPassword")
        BDDMockito
            .given(userRepository.save(ArgumentMatchers.any(User::class.java)))
            .willAnswer(Answer { invocation: InvocationOnMock? -> invocation!!.getArgument<Any?>(0) })

        userService.join("test@example.com", "password", "테스터", "서울")

        val userCaptor = ArgumentCaptor.forClass<User?, User?>(User::class.java)
        Mockito.verify(userRepository).save(userCaptor.capture())
        Assertions.assertThat(userCaptor.getValue()!!.password).isEqualTo("encodedPassword")
        Assertions.assertThat(userCaptor.getValue()!!.password).isNotEqualTo("password")
    }

    @Test
    @DisplayName("이메일 중복 시 예외 발생")
    fun join_duplicateEmail_throwsException() {
        BDDMockito
            .given(userRepository.findByEmail("test@example.com"))
            .willReturn(create("test@example.com", "pw", "nick", null))

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    userService.join(
                        "test@example.com",
                        "password",
                        "테스터",
                        null,
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.DUPLICATE_EMAIL)

        Mockito.verify(userRepository, Mockito.never()).save(ArgumentMatchers.any())
    }

    @Test
    @DisplayName("로그인 성공 시 AccessToken, RefreshToken 반환")
    fun login_success() {
        val userDetails = CustomUserDetails(1L, "test@example.com", UserRole.ROLE_USER, "테스터")
        val authentication: Authentication =
            UsernamePasswordAuthenticationToken(userDetails, "password", userDetails.getAuthorities())
        val expiresAt = Instant.now().plusSeconds(1209600)
        BDDMockito
            .given(authenticationManager.authenticate(ArgumentMatchers.any()))
            .willReturn(authentication)
        BDDMockito.given(jwtProvider.generateToken(authentication)).willReturn("access-token")
        BDDMockito.given(jwtProvider.generateRefreshToken(authentication)).willReturn("refresh-token")
        BDDMockito.given(jwtProvider.getTokenId("refresh-token")).willReturn("refresh-jti")
        BDDMockito.given<Instant>(jwtProvider.getExpiration("refresh-token")).willReturn(expiresAt)
        BDDMockito.given(refreshTokenHasher.hash("refresh-token")).willReturn("refresh-token-hash")

        val tokens = userService.login("test@example.com", "password", RefreshTokenMetadata(null, null))

        Assertions.assertThat(tokens.accessToken).isEqualTo("access-token")
        Assertions.assertThat(tokens.refreshToken).isEqualTo("refresh-token")
        Mockito.verify(refreshTokenStore).save(
            ArgumentMatchers.eq(1L) ?: 1L,
            ArgumentMatchers.eq("refresh-jti") ?: "refresh-jti",
            ArgumentMatchers.eq("refresh-token-hash") ?: "refresh-token-hash",
            ArgumentMatchers.eq(expiresAt) ?: expiresAt,
            ArgumentMatchers.any(RefreshTokenMetadata::class.java) ?: RefreshTokenMetadata(null, null),
        )
    }

    @Test
    @DisplayName("잘못된 비밀번호로 로그인 시 예외 발생")
    fun login_wrongPassword_throwsException() {
        BDDMockito
            .given(authenticationManager.authenticate(ArgumentMatchers.any()))
            .willThrow(BadCredentialsException("잘못된 인증 정보"))

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    userService.login(
                        "test@example.com",
                        "wrongPassword",
                        RefreshTokenMetadata(null, null),
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_CREDENTIAL)
    }

    @Test
    @DisplayName("유효한 리프레시 토큰으로 새 액세스 토큰 발급")
    fun refresh_success() {
        val userDetails = CustomUserDetails(1L, "test@example.com", UserRole.ROLE_USER, "테스터")
        val authentication: Authentication =
            UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities())
        val expiresAt = Instant.now().plusSeconds(1209600)
        BDDMockito.given(jwtProvider.validateToken("valid-refresh-token")).willReturn(true)
        BDDMockito.given(jwtProvider.getTokenId("valid-refresh-token")).willReturn("old-jti")
        BDDMockito
            .given(refreshTokenHasher.hash("valid-refresh-token"))
            .willReturn("valid-refresh-token-hash")
        BDDMockito
            .given<RefreshTokenRecord?>(refreshTokenStore.findByJti("old-jti"))
            .willReturn(
                RefreshTokenRecord(
                    1L,
                    "old-jti",
                    "valid-refresh-token-hash",
                    expiresAt,
                    null,
                    null,
                ),
            )
        BDDMockito
            .given<Authentication>(jwtProvider.getAuthentication("valid-refresh-token"))
            .willReturn(authentication)
        BDDMockito.given(jwtProvider.generateToken(authentication)).willReturn("new-access-token")
        BDDMockito.given(jwtProvider.generateRefreshToken(authentication)).willReturn("new-refresh-token")
        BDDMockito.given(jwtProvider.getTokenId("new-refresh-token")).willReturn("new-jti")
        BDDMockito.given<Instant>(jwtProvider.getExpiration("new-refresh-token")).willReturn(expiresAt)
        BDDMockito.given(refreshTokenHasher.hash("new-refresh-token")).willReturn("new-refresh-token-hash")

        val tokens = userService.refresh("valid-refresh-token", RefreshTokenMetadata(null, null))

        Assertions.assertThat(tokens.accessToken).isEqualTo("new-access-token")
        Assertions.assertThat(tokens.refreshToken).isEqualTo("new-refresh-token")
        val instantCaptor = ArgumentCaptor.forClass(Instant::class.java)

        Mockito.verify(refreshTokenStore).replace(
            ArgumentMatchers.eq("old-jti") ?: "old-jti",
            ArgumentMatchers.eq("new-jti") ?: "new-jti",
            instantCaptor.capture() ?: Instant.EPOCH,
        )
    }

    @Test
    @DisplayName("유효하지 않은 리프레시 토큰으로 재발급 시 예외 발생")
    fun refresh_invalidToken_throwsException() {
        BDDMockito.given(jwtProvider.validateToken("invalid-token")).willReturn(false)

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    userService.refresh(
                        "invalid-token",
                        RefreshTokenMetadata(null, null),
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN)
    }

    @Test
    @DisplayName("이미 교체된 리프레시 토큰 재사용 시 세션 체인 폐기")
    fun refresh_reusedToken_revokesTokenFamily() {
        val expiresAt = Instant.now().plusSeconds(1209600)
        BDDMockito.given(jwtProvider.validateToken("reused-refresh-token")).willReturn(true)
        BDDMockito.given(jwtProvider.getTokenId("reused-refresh-token")).willReturn("old-jti")
        BDDMockito
            .given(refreshTokenHasher.hash("reused-refresh-token"))
            .willReturn("reused-refresh-token-hash")
        BDDMockito
            .given<RefreshTokenRecord?>(refreshTokenStore.findByJti("old-jti"))
            .willReturn(
                RefreshTokenRecord(
                    1L,
                    "old-jti",
                    "reused-refresh-token-hash",
                    expiresAt,
                    null,
                    "new-jti",
                ),
            )

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    userService.refresh(
                        "reused-refresh-token",
                        RefreshTokenMetadata(null, null),
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.REUSED_REFRESH_TOKEN)

        val instantCaptor = ArgumentCaptor.forClass(Instant::class.java)

        Mockito.verify(refreshTokenStore).revokeTokenFamily(
            ArgumentMatchers.eq("old-jti") ?: "old-jti",
            instantCaptor.capture() ?: Instant.EPOCH,
        )
    }

    @Test
    @DisplayName("내 정보 조회 성공")
    fun getMe_success() {
        val user = create("test@example.com", "pw", "테스터", "서울")
        val userDetails = CustomUserDetails(1L, "test@example.com", UserRole.ROLE_USER, "테스터")
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.of(user))

        val result = userService.getMe(userDetails)

        Assertions.assertThat(result.email).isEqualTo("test@example.com")
        Assertions.assertThat(result.nickname).isEqualTo("테스터")
    }

    @Test
    @DisplayName("존재하지 않는 사용자 조회 시 예외 발생")
    fun getMe_userNotFound_throwsException() {
        val userDetails = CustomUserDetails(1L, "ghost@example.com", UserRole.ROLE_USER, "ghost")
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.empty())

        Assertions
            .assertThatThrownBy(ThrowableAssert.ThrowingCallable { userService.getMe(userDetails) })
            .isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.USER_NOT_FOUND)
    }

    @Test
    @DisplayName("내 정보 수정 성공")
    fun updateMyInfo_success() {
        val user = create("test@example.com", "pw", "테스터", "서울")
        ReflectionTestUtils.setField(user, "userId", 1L)
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.now())
        val userDetails = CustomUserDetails(1L, "test@example.com", UserRole.ROLE_USER, "테스터")
        val request = UserMeUpdateRequest("수정닉네임", "부산")
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.of(user))

        val result = userService.updateMyInfo(userDetails, request)

        Assertions.assertThat(result.email).isEqualTo("test@example.com")
        Assertions.assertThat(result.nickname).isEqualTo("수정닉네임")
        Assertions.assertThat(result.address).isEqualTo("부산")
        Assertions.assertThat(user.nickname).isEqualTo("수정닉네임")
        Assertions.assertThat(user.address).isEqualTo("부산")
    }

    @Test
    @DisplayName("존재하지 않는 사용자 정보 수정 시 예외 발생")
    fun updateMyInfo_userNotFound_throwsException() {
        val userDetails = CustomUserDetails(1L, "ghost@example.com", UserRole.ROLE_USER, "ghost")
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.empty())

        Assertions
            .assertThatThrownBy(
                ThrowableAssert.ThrowingCallable {
                    userService.updateMyInfo(
                        userDetails,
                        UserMeUpdateRequest("수정닉네임", "부산"),
                    )
                },
            ).isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.USER_NOT_FOUND)
    }

    @Test
    @DisplayName("기본 배송지 업데이트 성공")
    fun updateDefaultAddress_success() {
        val user = create("test@example.com", "pw", "테스터", "서울")
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.of(user))

        userService.updateDefaultAddress(1L, "부산")

        Assertions.assertThat(user.nickname).isEqualTo("테스터")
        Assertions.assertThat(user.address).isEqualTo("부산")
    }

    @Test
    @DisplayName("존재하지 않는 사용자의 기본 배송지 업데이트 시 예외 발생")
    fun updateDefaultAddress_userNotFound_throwsException() {
        BDDMockito.given(userRepository.findById(1L)).willReturn(Optional.empty())

        Assertions
            .assertThatThrownBy(ThrowableAssert.ThrowingCallable { userService.updateDefaultAddress(1L, "부산") })
            .isInstanceOf(CustomException::class.java)
            .extracting<ErrorCode> { e: Throwable? -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.USER_NOT_FOUND)
    }
}
