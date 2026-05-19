package com.team8.backend.domain.user.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.request.SignupRequest
import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest
import com.team8.backend.domain.user.repository.RefreshTokenSessionRepository
import jakarta.servlet.http.Cookie
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.result.MockMvcResultMatchers
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext

@SpringBootTest
@ActiveProfiles("test")
@Transactional
internal class UserControllerTest {
    @Autowired
    private lateinit var wac: WebApplicationContext

    @Autowired
    private lateinit var refreshTokenSessionRepository: RefreshTokenSessionRepository

    private lateinit var mockMvc: MockMvc
    private val objectMapper = ObjectMapper()

    @BeforeEach
    fun setUp() {
        mockMvc =
            MockMvcBuilders
                .webAppContextSetup(wac)
                .apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity())
                .build()
    }

    @Throws(Exception::class)
    private fun signup(
        email: String,
        password: String,
        nickname: String,
    ) {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(SignupRequest(email, password, nickname, null))),
            ).andExpect(MockMvcResultMatchers.status().isCreated())
    }

    @Throws(Exception::class)
    private fun login(
        email: String,
        password: String,
    ): String? {
        val result =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(LoginRequest(email, password))),
                ).andExpect(MockMvcResultMatchers.status().isOk())
                .andReturn()

        return objectMapper
            .readTree(result.getResponse().getContentAsString())
            .get("result")
            .get("accessToken")
            .asText()
    }

    @Throws(Exception::class)
    private fun loginAndGetRefreshTokenCookie(
        email: String,
        password: String,
    ): Cookie {
        val result =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(LoginRequest(email, password))),
                ).andExpect(MockMvcResultMatchers.status().isOk())
                .andReturn()

        return result.getResponse().getCookie("refreshToken")!!
    }

    @Test
    @DisplayName("회원가입 성공")
    @Throws(Exception::class)
    fun signup_success() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(SignupRequest(EMAIL, PASSWORD, NICKNAME, null))),
            ).andExpect(MockMvcResultMatchers.status().isCreated())
    }

    @Test
    @DisplayName("이메일 형식이 잘못된 경우 회원가입 실패")
    @Throws(Exception::class)
    fun signup_invalidEmail_fail() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(SignupRequest("not-an-email", PASSWORD, NICKNAME, null))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("닉네임 없는 경우 회원가입 실패")
    @Throws(Exception::class)
    fun signup_blankNickname_fail() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(SignupRequest(EMAIL, PASSWORD, "", null))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("이메일 중복 시 회원가입 실패")
    @Throws(Exception::class)
    fun signup_duplicateEmail_fail() {
        signup(
            EMAIL,
            PASSWORD,
            NICKNAME,
        )

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/signup")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(SignupRequest(EMAIL, PASSWORD, "다른닉네임", null))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("로그인 성공 시 AccessToken 반환 및 RefreshToken 쿠키 설정+ anan_token 삭제확인")
    @Throws(Exception::class)
    fun login_success() {
        signup(EMAIL, PASSWORD, NICKNAME)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/login")
                    .cookie(Cookie("anon_token", "mock-anon-token"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(LoginRequest(EMAIL, PASSWORD))),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.accessToken").isNotEmpty())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.refreshToken").doesNotExist())
            .andExpect(MockMvcResultMatchers.cookie().exists("refreshToken"))
            .andExpect(MockMvcResultMatchers.cookie().httpOnly("refreshToken", true))
            // 로그인 시 anon_token 삭제 확인
            .andExpect(MockMvcResultMatchers.cookie().maxAge("anon_token", 0))

        Assertions.assertThat(refreshTokenSessionRepository.count()).isEqualTo(1)
    }

    @Test
    @DisplayName("로그인 요청 검증 실패")
    @Throws(Exception::class)
    fun login_invalidRequest_fail() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(LoginRequest("", PASSWORD))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(LoginRequest(EMAIL, ""))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(LoginRequest("not-an-email", PASSWORD))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("잘못된 비밀번호로 로그인 실패")
    @Throws(Exception::class)
    fun login_wrongPassword_fail() {
        signup(EMAIL, PASSWORD, NICKNAME)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(LoginRequest(EMAIL, "wrongPassword"))),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("RefreshToken 쿠키로 새 AccessToken 발급")
    @Throws(Exception::class)
    fun refresh_success() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val refreshTokenCookie = loginAndGetRefreshTokenCookie(EMAIL, PASSWORD)

        val result =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post("/api/users/refresh")
                        .cookie(refreshTokenCookie),
                ).andExpect(MockMvcResultMatchers.status().isOk())
                .andExpect(MockMvcResultMatchers.jsonPath("$.result.accessToken").isNotEmpty())
                .andExpect(MockMvcResultMatchers.cookie().exists("refreshToken"))
                .andReturn()

        val rotatedRefreshTokenCookie = result.getResponse().getCookie("refreshToken")
        Assertions.assertThat<Cookie?>(rotatedRefreshTokenCookie).isNotNull()
        Assertions
            .assertThat(rotatedRefreshTokenCookie!!.getValue())
            .isNotEqualTo(refreshTokenCookie!!.getValue())
        Assertions.assertThat(refreshTokenSessionRepository.count()).isEqualTo(2)
    }

    @Test
    @DisplayName("교체된 RefreshToken 재사용 시 401")
    @Throws(Exception::class)
    fun refresh_reusedCookie_unauthorized() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val oldRefreshTokenCookie = loginAndGetRefreshTokenCookie(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/refresh")
                    .cookie(oldRefreshTokenCookie),
            ).andExpect(MockMvcResultMatchers.status().isOk())

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/refresh")
                    .cookie(oldRefreshTokenCookie),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("RefreshToken 쿠키 없이 재발급 시 400")
    @Throws(Exception::class)
    fun refresh_noCookie_fail() {
        mockMvc
            .perform(MockMvcRequestBuilders.post("/api/users/refresh"))
            .andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("유효하지 않은 RefreshToken 쿠키로 재발급 시 401")
    @Throws(Exception::class)
    fun refresh_invalidCookie_unauthorized() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/refresh")
                    .cookie(Cookie("refreshToken", "invalid-refresh-token")),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("로그아웃 성공 시 RefreshToken 쿠키 삭제")
    @Throws(Exception::class)
    fun logout_success() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/logout")
                    .header("Authorization", "Bearer " + token),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.cookie().maxAge("refreshToken", 0))
    }

    @Test
    @DisplayName("로그아웃 후 기존 RefreshToken으로 재발급 시 401")
    @Throws(Exception::class)
    fun logout_thenRefresh_unauthorized() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val refreshTokenCookie = loginAndGetRefreshTokenCookie(EMAIL, PASSWORD)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/logout")
                    .header("Authorization", "Bearer " + token)
                    .cookie(refreshTokenCookie),
            ).andExpect(MockMvcResultMatchers.status().isOk())

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/users/refresh")
                    .cookie(refreshTokenCookie),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("토큰 없이 로그아웃 시 401")
    @Throws(Exception::class)
    fun logout_noToken_unauthorized() {
        mockMvc
            .perform(MockMvcRequestBuilders.post("/api/users/logout"))
            .andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("내 정보 조회 성공")
    @Throws(Exception::class)
    fun getMe_success() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .get("/api/users/me")
                    .header("Authorization", "Bearer " + token),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.email").value(EMAIL))
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.nickname").value(NICKNAME))
    }

    @Test
    @DisplayName("토큰 없이 내 정보 조회 시 401")
    @Throws(Exception::class)
    fun getMe_noToken_unauthorized() {
        mockMvc
            .perform(MockMvcRequestBuilders.get("/api/users/me"))
            .andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("유효하지 않은 토큰으로 내 정보 조회 시 401")
    @Throws(Exception::class)
    fun getMe_invalidToken_unauthorized() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .get("/api/users/me")
                    .header("Authorization", "Bearer invalid.token.value"),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("내 정보 수정 성공")
    @Throws(Exception::class)
    fun updateMyInfo_success() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("수정닉네임", "부산"))),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.email").value(EMAIL))
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.nickname").value("수정닉네임"))
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.address").value("부산"))
    }

    @Test
    @DisplayName("내 정보 수정 후 조회 시 변경된 정보 반환")
    @Throws(Exception::class)
    fun updateMyInfo_thenGetMe_returnsUpdatedProfile() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("수정닉네임", "부산"))),
            ).andExpect(MockMvcResultMatchers.status().isOk())

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .get("/api/users/me")
                    .header("Authorization", "Bearer " + token),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.email").value(EMAIL))
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.nickname").value("수정닉네임"))
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.address").value("부산"))
    }

    @Test
    @DisplayName("토큰 없이 내 정보 수정 시 401")
    @Throws(Exception::class)
    fun updateMyInfo_noToken_unauthorized() {
        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("수정닉네임", "부산"))),
            ).andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("빈 닉네임으로 내 정보 수정 실패")
    @Throws(Exception::class)
    fun updateMyInfo_blankNickname_fail() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("", "부산"))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("50자를 초과한 닉네임으로 내 정보 수정 실패")
    @Throws(Exception::class)
    fun updateMyInfo_tooLongNickname_fail() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("가".repeat(51), "부산"))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    @Test
    @DisplayName("255자를 초과한 주소로 내 정보 수정 실패")
    @Throws(Exception::class)
    fun updateMyInfo_tooLongAddress_fail() {
        signup(EMAIL, PASSWORD, NICKNAME)
        val token = login(EMAIL, PASSWORD)

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .put("/api/users/me")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(UserMeUpdateRequest("수정닉네임", "가".repeat(256)))),
            ).andExpect(MockMvcResultMatchers.status().is4xxClientError())
    }

    companion object {
        private const val EMAIL = "test@example.com"
        private const val PASSWORD = "password123"
        private const val NICKNAME = "테스터"
    }
}
