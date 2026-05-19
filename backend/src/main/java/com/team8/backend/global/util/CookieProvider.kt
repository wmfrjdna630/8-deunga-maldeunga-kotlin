package com.team8.backend.global.util

import jakarta.servlet.http.HttpServletResponse
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component

@Component
class CookieProvider {
    @Value("\${custom.cookie.secure}")
    private val secure = false

    @Value("\${custom.jwt.refreshExpireSeconds}")
    private val refreshExpireSeconds: Long = 0

    fun setRefreshTokenCookie(
        response: HttpServletResponse,
        token: String?,
    ) {
        setHttpOnlyCookie(response, REFRESH_TOKEN_COOKIE, token, Duration.ofSeconds(refreshExpireSeconds))
    }

    fun clearRefreshTokenCookie(response: HttpServletResponse) {
        clearHttpOnlyCookie(response, REFRESH_TOKEN_COOKIE)
    }

    fun setHttpOnlyCookie(
        response: HttpServletResponse,
        name: String,
        value: String?,
        maxAge: Duration,
    ) {
        val cookie =
            ResponseCookie
                .from(name, value)
                .httpOnly(true)
                .secure(secure)
                .path("/")
                .sameSite("Lax")
                .maxAge(maxAge)
                .build()
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString())
    }

    fun clearHttpOnlyCookie(
        response: HttpServletResponse,
        name: String,
    ) {
        val cookie =
            ResponseCookie
                .from(name, "")
                .httpOnly(true)
                .secure(secure)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build()
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString())
    }

    companion object {
        private const val REFRESH_TOKEN_COOKIE = "refreshToken"
    }
}
