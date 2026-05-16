package com.team8.backend.global.security.oauth;

import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.domain.oauth.service.OAuthLinkCookieService;
import com.team8.backend.domain.oauth.service.OAuthService;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.service.RefreshTokenMetadata;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.util.CookieProvider;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private final ObjectProvider<OAuthService> oauthServiceProvider;
    private final OAuthLinkCookieService oauthLinkCookieService;
    private final CookieProvider cookieProvider;

    @Value("${custom.oauth.frontend-callback-url:http://localhost:3000/oauth/callback}")
    private String frontendCallbackUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {
        if (!(authentication instanceof OAuth2AuthenticationToken oauthAuthentication)
                || !(oauthAuthentication.getPrincipal() instanceof CustomOAuth2User oauthUser)) {
            response.sendRedirect(frontendRedirect("error", "UNSUPPORTED_OAUTH_PROVIDER"));
            return;
        }

        try {
            OAuthProvider provider = oauthUser.getOauthUserInfo().provider;
            OAuthLinkCookieService.LinkRequest linkRequest = oauthLinkCookieService.get(request);

            if (linkRequest != null && linkRequest.provider == provider) {
                linkRequest = null;
            }

            oauthLinkCookieService.clear(response);
            if (linkRequest != null) {
                oauthServiceProvider.getObject().link(oauthUser.getOauthUserInfo(), linkRequest.userId);
                response.sendRedirect(frontendRedirect("success", "link_success"));
                return;
            }

            if (oauthUser.getStatus() == OAuthLoginStatus.EMAIL_CONFLICT) {
                response.sendRedirect(frontendRedirect(
                        "error",
                        "OAUTH_EMAIL_CONFLICT",
                        provider.pathName(),
                        oauthUser.getOauthUserInfo().email
                ));
                return;
            }

            TokenPair tokens = oauthServiceProvider.getObject().loginOrCreate(oauthUser.getOauthUserInfo(), tokenMetadata(request));
            cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken);
            response.sendRedirect(frontendRedirect("success", "login_success"));
        } catch (CustomException e) {
            oauthLinkCookieService.clear(response);
            response.sendRedirect(frontendRedirect("error", e.getErrorCode().name()));
        }
    }

    private String frontendRedirect(String result, String status) {
        return frontendRedirect(result, status, null, null);
    }

    private String frontendRedirect(String result, String status, String provider, String email) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(frontendCallbackUrl)
                .queryParam("result", result)
                .queryParam("status", status);
        if (provider != null) {
            builder.queryParam("provider", provider);
        }
        if (email != null) {
            builder.queryParam("email", email);
        }
        return builder.build().encode().toUriString();
    }

    private RefreshTokenMetadata tokenMetadata(HttpServletRequest request) {
        return new RefreshTokenMetadata(request.getHeader("User-Agent"), request.getRemoteAddr());
    }
}
