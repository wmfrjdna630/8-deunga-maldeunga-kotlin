package com.team8.backend.domain.user.service;

import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.dto.response.UserMeResponse;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import com.team8.backend.global.security.CustomUserDetails;
import com.team8.backend.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtProvider jwtProvider;

    @InjectMocks private UserService userService;

    @Test
    @DisplayName("회원가입 성공")
    void join_success() {
        given(userRepository.findByEmail(anyString())).willReturn(Optional.empty());
        given(passwordEncoder.encode(anyString())).willReturn("encodedPassword");
        given(userRepository.save(any(User.class)))
                .willReturn(User.create("test@example.com", "encodedPassword", "테스터", null));

        userService.join("test@example.com", "password", "테스터", null);

        verify(userRepository).save(any(User.class));
    }

    @Test
    @DisplayName("회원가입 시 비밀번호를 암호화해서 저장한다")
    void join_encodesPasswordBeforeSave() {
        given(userRepository.findByEmail(anyString())).willReturn(Optional.empty());
        given(passwordEncoder.encode("password")).willReturn("encodedPassword");
        given(userRepository.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));

        userService.join("test@example.com", "password", "테스터", "서울");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPassword()).isEqualTo("encodedPassword");
        assertThat(userCaptor.getValue().getPassword()).isNotEqualTo("password");
    }

    @Test
    @DisplayName("이메일 중복 시 예외 발생")
    void join_duplicateEmail_throwsException() {
        given(userRepository.findByEmail("test@example.com"))
                .willReturn(Optional.of(User.create("test@example.com", "pw", "nick", null)));

        assertThatThrownBy(() -> userService.join("test@example.com", "password", "테스터", null))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.DUPLICATE_EMAIL);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("로그인 성공 시 AccessToken, RefreshToken 반환")
    void login_success() {
        Authentication authentication = new UsernamePasswordAuthenticationToken("test@example.com", "password");
        given(authenticationManager.authenticate(any())).willReturn(authentication);
        given(jwtProvider.generateToken(authentication)).willReturn("access-token");
        given(jwtProvider.generateRefreshToken(authentication)).willReturn("refresh-token");

        TokenPair tokens = userService.login("test@example.com", "password");

        assertThat(tokens.accessToken()).isEqualTo("access-token");
        assertThat(tokens.refreshToken()).isEqualTo("refresh-token");
    }

    @Test
    @DisplayName("잘못된 비밀번호로 로그인 시 예외 발생")
    void login_wrongPassword_throwsException() {
        given(authenticationManager.authenticate(any()))
                .willThrow(new BadCredentialsException("잘못된 인증 정보"));

        assertThatThrownBy(() -> userService.login("test@example.com", "wrongPassword"))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_CREDENTIAL);
    }

    @Test
    @DisplayName("유효한 리프레시 토큰으로 새 액세스 토큰 발급")
    void refresh_success() {
        Authentication authentication = new UsernamePasswordAuthenticationToken("test@example.com", null);
        given(jwtProvider.validateToken("valid-refresh-token")).willReturn(true);
        given(jwtProvider.getAuthentication("valid-refresh-token")).willReturn(authentication);
        given(jwtProvider.generateToken(authentication)).willReturn("new-access-token");

        String newAccessToken = userService.refresh("valid-refresh-token");

        assertThat(newAccessToken).isEqualTo("new-access-token");
    }

    @Test
    @DisplayName("유효하지 않은 리프레시 토큰으로 재발급 시 예외 발생")
    void refresh_invalidToken_throwsException() {
        given(jwtProvider.validateToken("invalid-token")).willReturn(false);

        assertThatThrownBy(() -> userService.refresh("invalid-token"))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("내 정보 조회 성공")
    void getMe_success() {
        User user = User.create("test@example.com", "pw", "테스터", "서울");
        CustomUserDetails userDetails = new CustomUserDetails(user);
        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));

        User result = userService.getMe(userDetails);

        assertThat(result.getEmail()).isEqualTo("test@example.com");
        assertThat(result.getNickname()).isEqualTo("테스터");
    }

    @Test
    @DisplayName("존재하지 않는 사용자 조회 시 예외 발생")
    void getMe_userNotFound_throwsException() {
        CustomUserDetails userDetails = new CustomUserDetails(
                User.create("ghost@example.com", "pw", "ghost", null)
        );
        given(userRepository.findByEmail(anyString())).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getMe(userDetails))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    @DisplayName("내 정보 수정 성공")
    void updateMyInfo_success() {
        User user = User.create("test@example.com", "pw", "테스터", "서울");
        CustomUserDetails userDetails = new CustomUserDetails(user);
        UserMeUpdateRequest request = new UserMeUpdateRequest("수정닉네임", "부산");
        given(userRepository.findByEmail("test@example.com")).willReturn(Optional.of(user));

        UserMeResponse result = userService.updateMyInfo(userDetails, request);

        assertThat(result.email()).isEqualTo("test@example.com");
        assertThat(result.nickname()).isEqualTo("수정닉네임");
        assertThat(result.address()).isEqualTo("부산");
        assertThat(user.getNickname()).isEqualTo("수정닉네임");
        assertThat(user.getAddress()).isEqualTo("부산");
    }

    @Test
    @DisplayName("존재하지 않는 사용자 정보 수정 시 예외 발생")
    void updateMyInfo_userNotFound_throwsException() {
        CustomUserDetails userDetails = new CustomUserDetails(
                User.create("ghost@example.com", "pw", "ghost", null)
        );
        given(userRepository.findByEmail("ghost@example.com")).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateMyInfo(
                userDetails,
                new UserMeUpdateRequest("수정닉네임", "부산")
        ))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }

    @Test
    @DisplayName("기본 배송지 업데이트 성공")
    void updateDefaultAddress_success() {
        User user = User.create("test@example.com", "pw", "테스터", "서울");
        given(userRepository.findById(1L)).willReturn(Optional.of(user));

        userService.updateDefaultAddress(1L, "부산");

        assertThat(user.getNickname()).isEqualTo("테스터");
        assertThat(user.getAddress()).isEqualTo("부산");
    }

    @Test
    @DisplayName("존재하지 않는 사용자의 기본 배송지 업데이트 시 예외 발생")
    void updateDefaultAddress_userNotFound_throwsException() {
        given(userRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> userService.updateDefaultAddress(1L, "부산"))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
    }
}
