package com.team8.backend.domain.oauth.service

import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.security.JwtProvider
import com.team8.backend.global.util.CookieProvider
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.time.Duration
import org.springframework.stereotype.Component

@Component
class OAuthLinkCookieService(
    private val jwtProvider: JwtProvider,
    private val cookieProvider: CookieProvider,
) {
    fun set(
        response: HttpServletResponse,
        provider: OAuthProvider,
        userId: Long,
    ) {
        val value = jwtProvider.generateOAuthLinkToken(provider.name, userId, LINK_TTL.toSeconds())
        cookieProvider.setHttpOnlyCookie(response, LINK_COOKIE, value, LINK_TTL)
    }

    fun get(request: HttpServletRequest): LinkRequest? {
        val cookies = request.cookies ?: return null

        val cookie = cookies.firstOrNull { it.name == LINK_COOKIE } ?: return null

        return parse(cookie.value)
    }

    fun clear(response: HttpServletResponse) {
        cookieProvider.clearHttpOnlyCookie(response, LINK_COOKIE)
    }

    private fun parse(token: String): LinkRequest {
        try {
            if (!jwtProvider.validateToken(token)) {
                throw CustomException(ErrorCode.INVALID_OAUTH_STATE)
            }

            val purpose = jwtProvider.getClaim(token, "purpose")
            if (PURPOSE != purpose) {
                throw CustomException(ErrorCode.INVALID_OAUTH_STATE)
            }

            val provider = OAuthProvider.valueOf(jwtProvider.getClaim(token, "provider"))
            val userId = jwtProvider.getSubjectAsLong(token)
            return LinkRequest(provider, userId)
        } catch (_: IllegalArgumentException) {
            throw CustomException(ErrorCode.INVALID_OAUTH_STATE)
        }
    }

    data class LinkRequest(
        val provider: OAuthProvider,
        val userId: Long,
    )

    companion object {
        const val LINK_COOKIE: String = "oauthLink"

        private val LINK_TTL: Duration = Duration.ofMinutes(5)
        private const val PURPOSE = "oauth_link"
    }
}
