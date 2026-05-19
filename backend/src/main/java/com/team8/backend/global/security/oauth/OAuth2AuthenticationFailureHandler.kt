package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.service.OAuthLinkCookieService
import jakarta.servlet.ServletException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.io.IOException
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.authentication.AuthenticationFailureHandler
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder

@Component
class OAuth2AuthenticationFailureHandler(
    private val oauthLinkCookieService: OAuthLinkCookieService,
) : AuthenticationFailureHandler {
    @Value("\${custom.oauth.frontend-callback-url:http://localhost:3000/oauth/callback}")
    private val frontendCallbackUrl: String? = null

    @Throws(IOException::class, ServletException::class)
    override fun onAuthenticationFailure(
        request: HttpServletRequest,
        response: HttpServletResponse,
        exception: AuthenticationException,
    ) {
        oauthLinkCookieService.clear(response)
        response.sendRedirect(
            UriComponentsBuilder
                .fromUriString(frontendCallbackUrl!!)
                .queryParam("result", "error")
                .queryParam("status", "OAUTH_AUTHENTICATION_FAILED")
                .build()
                .encode()
                .toUriString(),
        )
    }
}
