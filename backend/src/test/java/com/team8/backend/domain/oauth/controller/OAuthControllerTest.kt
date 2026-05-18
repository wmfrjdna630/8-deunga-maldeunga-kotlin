package com.team8.backend.domain.oauth.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.request.SignupRequest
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
internal class OAuthControllerTest {
    @Autowired
    private lateinit var wac: WebApplicationContext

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

    @Test
    @DisplayName("OAuth 연동 시작은 인증이 필요하다")
    @Throws(Exception::class)
    fun oauthLinkStart_requiresAuthentication() {
        mockMvc
            .perform(MockMvcRequestBuilders.post("/api/oauth/google/link/start"))
            .andExpect(MockMvcResultMatchers.status().isUnauthorized())
    }

    @Test
    @DisplayName("인증된 사용자는 OAuth 연동 URL을 발급받는다")
    @Throws(Exception::class)
    fun oauthLinkStart_authenticated_returnsAuthorizationUrl() {
        signup("link@example.com", "password123", "연동유저")
        val accessToken = login("link@example.com", "password123")

        mockMvc
            .perform(
                MockMvcRequestBuilders
                    .post("/api/oauth/naver/link/start")
                    .header("Authorization", "Bearer " + accessToken),
            ).andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.result.authorizationUrl").value("/oauth2/authorization/naver"))
            .andExpect(MockMvcResultMatchers.cookie().exists("oauthLink"))
            .andExpect(MockMvcResultMatchers.cookie().httpOnly("oauthLink", true))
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
    ): String {
        val result =
            mockMvc
                .perform(
                    MockMvcRequestBuilders
                        .post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(LoginRequest(email, password))),
                ).andExpect(MockMvcResultMatchers.status().isOk())
                .andReturn()

        val accessToken =
            objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("result")
                .get("accessToken")
                .asText()
        Assertions.assertThat(accessToken).isNotBlank()
        return accessToken
    }
}
