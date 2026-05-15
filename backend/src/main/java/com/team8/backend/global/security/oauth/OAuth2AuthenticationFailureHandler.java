package com.team8.backend.global.security.oauth;

import com.team8.backend.domain.oauth.service.OAuthLinkCookieService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationFailureHandler implements AuthenticationFailureHandler {

    private final OAuthLinkCookieService oauthLinkCookieService;

    @Value("${custom.oauth.frontend-callback-url:http://localhost:3000/oauth/callback}")
    private String frontendCallbackUrl;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException, ServletException {
        oauthLinkCookieService.clear(response);
        response.sendRedirect(UriComponentsBuilder.fromUriString(frontendCallbackUrl)
                .queryParam("result", "error")
                .queryParam("status", "OAUTH_AUTHENTICATION_FAILED")
                .build()
                .encode()
                .toUriString());
    }
}
