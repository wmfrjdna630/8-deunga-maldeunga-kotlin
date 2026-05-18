package com.team8.backend.global.security

import com.team8.backend.domain.user.entity.UserRole
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication

internal class JwtProviderTest {
    private lateinit var jwtProvider: JwtProvider

    @BeforeEach
    fun setUp() {
        jwtProvider = JwtProvider(SECRET, 1800, 1209600)
    }

    private fun createAuthentication(): Authentication {
        val userDetails = CustomUserDetails(1L, "test@example.com", UserRole.ROLE_USER, "test")
        return UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities())
    }

    @Test
    @DisplayName("토큰 생성 성공")
    fun generateToken_success() {
        val token = jwtProvider.generateToken(createAuthentication())

        Assertions.assertThat(token).isNotBlank()
    }

    @Test
    @DisplayName("유효한 토큰 검증 성공")
    fun validateToken_validToken() {
        val token = jwtProvider.generateToken(createAuthentication())

        Assertions.assertThat(jwtProvider.validateToken(token)).isTrue()
    }

    @Test
    @DisplayName("변조된 토큰 검증 실패")
    fun validateToken_tamperedToken() {
        Assertions.assertThat(jwtProvider.validateToken("invalid.token.value")).isFalse()
    }

    @Test
    @DisplayName("만료된 토큰 검증 실패")
    @Throws(InterruptedException::class)
    fun validateToken_expiredToken() {
        val shortLivedProvider = JwtProvider(SECRET, 1, 1209600)
        val token = shortLivedProvider.generateToken(createAuthentication())

        Thread.sleep(1100)

        Assertions.assertThat(shortLivedProvider.validateToken(token)).isFalse()
    }

    @Test
    @DisplayName("리프레시 토큰 생성 성공")
    fun generateRefreshToken_success() {
        val token = jwtProvider.generateRefreshToken(createAuthentication())

        Assertions.assertThat(token).isNotBlank()
        Assertions.assertThat(jwtProvider.getTokenId(token)).isNotBlank()
        Assertions.assertThat(jwtProvider.getExpiration(token)).isNotNull()
    }

    @Test
    @DisplayName("리프레시 토큰 만료 시간이 지나면 검증 실패")
    @Throws(InterruptedException::class)
    fun generateRefreshToken_expires() {
        val shortLivedProvider = JwtProvider(SECRET, 1800, 1)
        val refreshToken = shortLivedProvider.generateRefreshToken(createAuthentication())

        Thread.sleep(1100)

        Assertions.assertThat(shortLivedProvider.validateToken(refreshToken)).isFalse()
    }

    @Test
    @DisplayName("리프레시 토큰에서 인증 정보 추출")
    fun getAuthentication_fromRefreshToken() {
        val refreshToken = jwtProvider.generateRefreshToken(createAuthentication())

        val authentication = jwtProvider.getAuthentication(refreshToken)
        val userDetails = authentication.getPrincipal() as CustomUserDetails?

        Assertions.assertThat(userDetails!!.getUsername()).isEqualTo("test@example.com")
        Assertions.assertThat(userDetails.userId).isEqualTo(1L)
    }

    @Test
    @DisplayName("토큰에서 인증 정보 추출")
    fun getAuthentication_success() {
        val token = jwtProvider.generateToken(createAuthentication())

        val authentication = jwtProvider.getAuthentication(token)
        val userDetails = authentication.getPrincipal() as CustomUserDetails?

        Assertions.assertThat(userDetails!!.getUsername()).isEqualTo("test@example.com")
        Assertions.assertThat(userDetails.userId).isEqualTo(1L)
        Assertions.assertThat(userDetails.getAuthorities()).hasSize(1)
        Assertions
            .assertThat(
                userDetails
                    .getAuthorities()
                    .iterator()
                    .next()
                    .getAuthority(),
            ).isEqualTo("ROLE_USER")
    }

    @Test
    @DisplayName("OAuth 연동 토큰 생성 및 클레임 추출")
    fun generateOAuthLinkToken_success() {
        val token = jwtProvider.generateOAuthLinkToken("GOOGLE", 1L, 300)

        Assertions.assertThat(jwtProvider.validateToken(token)).isTrue()
        Assertions.assertThat(jwtProvider.getSubjectAsLong(token)).isEqualTo(1L)
        Assertions.assertThat(jwtProvider.getClaim(token, "purpose")).isEqualTo("oauth_link")
        Assertions.assertThat(jwtProvider.getClaim(token, "provider")).isEqualTo("GOOGLE")
    }

    companion object {
        private const val SECRET = "test-secret-key-that-is-at-least-32-characters-long-for-hs256"
    }
}
