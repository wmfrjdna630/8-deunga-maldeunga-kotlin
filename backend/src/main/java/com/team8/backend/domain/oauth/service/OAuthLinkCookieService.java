package com.team8.backend.domain.oauth.service;

import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import com.team8.backend.global.security.JwtProvider;
import com.team8.backend.global.util.CookieProvider;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class OAuthLinkCookieService {

    public static final String LINK_COOKIE = "oauthLink";

    private static final Duration LINK_TTL = Duration.ofMinutes(5);
    private static final String PURPOSE = "oauth_link";

    private final JwtProvider jwtProvider;
    private final CookieProvider cookieProvider;

    public void set(HttpServletResponse response, OAuthProvider provider, Long userId) {
        String value = jwtProvider.generateOAuthLinkToken(provider.name(), userId, LINK_TTL.toSeconds());
        cookieProvider.setHttpOnlyCookie(response, LINK_COOKIE, value, LINK_TTL);
    }

    public Optional<LinkRequest> get(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(cookie -> LINK_COOKIE.equals(cookie.getName()))
                .findFirst()
                .map(Cookie::getValue)
                .map(this::parse);
    }

    public void clear(HttpServletResponse response) {
        cookieProvider.clearHttpOnlyCookie(response, LINK_COOKIE);
    }

    private LinkRequest parse(String token) {
        try {
            if (!jwtProvider.validateToken(token)) {
                throw new CustomException(ErrorCode.INVALID_OAUTH_STATE);
            }

            String purpose = jwtProvider.getClaim(token, "purpose");
            if (!PURPOSE.equals(purpose)) {
                throw new CustomException(ErrorCode.INVALID_OAUTH_STATE);
            }

            OAuthProvider provider = OAuthProvider.valueOf(jwtProvider.getClaim(token, "provider"));
            Long userId = jwtProvider.getSubjectAsLong(token);
            return new LinkRequest(provider, userId);
        } catch (IllegalArgumentException e) {
            throw new CustomException(ErrorCode.INVALID_OAUTH_STATE);
        }
    }

    public record LinkRequest(OAuthProvider provider, Long userId) {}
}
