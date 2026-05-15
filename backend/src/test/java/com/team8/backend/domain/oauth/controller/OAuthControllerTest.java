package com.team8.backend.domain.oauth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.team8.backend.domain.user.dto.request.LoginRequest;
import com.team8.backend.domain.user.dto.request.SignupRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OAuthControllerTest {

    @Autowired private WebApplicationContext wac;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(wac)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    @DisplayName("OAuth 연동 시작은 인증이 필요하다")
    void oauthLinkStart_requiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/oauth/google/link/start"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증된 사용자는 OAuth 연동 URL을 발급받는다")
    void oauthLinkStart_authenticated_returnsAuthorizationUrl() throws Exception {
        signup("link@example.com", "password123", "연동유저");
        String accessToken = login("link@example.com", "password123");

        mockMvc.perform(post("/api/oauth/naver/link/start")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.authorizationUrl").value("/oauth2/authorization/naver"))
                .andExpect(cookie().exists("oauthLink"))
                .andExpect(cookie().httpOnly("oauthLink", true));
    }

    private void signup(String email, String password, String nickname) throws Exception {
        mockMvc.perform(post("/api/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SignupRequest(email, password, nickname, null))))
                .andExpect(status().isCreated());
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();

        String accessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("result")
                .get("accessToken")
                .asText();
        assertThat(accessToken).isNotBlank();
        return accessToken;
    }
}
