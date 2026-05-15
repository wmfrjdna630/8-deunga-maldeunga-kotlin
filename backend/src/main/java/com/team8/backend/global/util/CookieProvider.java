package com.team8.backend.global.util;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class CookieProvider {

    private static final String REFRESH_TOKEN_COOKIE = "refreshToken";

    @Value("${custom.cookie.secure}")
    private boolean secure;

    @Value("${custom.jwt.refreshExpireSeconds}")
    private long refreshExpireSeconds;

    public void setRefreshTokenCookie(HttpServletResponse response, String token) {
        setHttpOnlyCookie(response, REFRESH_TOKEN_COOKIE, token, Duration.ofSeconds(refreshExpireSeconds));
    }

    public void clearRefreshTokenCookie(HttpServletResponse response) {
        clearHttpOnlyCookie(response, REFRESH_TOKEN_COOKIE);
    }

    public void setHttpOnlyCookie(HttpServletResponse response, String name, String value, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .path("/")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clearHttpOnlyCookie(HttpServletResponse response, String name) {
        ResponseCookie cookie = ResponseCookie.from(name, "")
                .httpOnly(true)
                .secure(secure)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
