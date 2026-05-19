package com.team8.backend.global.security.oauth

import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.domain.oauth.service.OAuthLinkCookieService
import com.team8.backend.domain.oauth.service.OAuthService
import com.team8.backend.domain.user.service.RefreshTokenMetadata
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.util.CookieProvider
import jakarta.servlet.ServletException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.io.IOException
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.core.Authentication
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken
import org.springframework.security.web.authentication.AuthenticationSuccessHandler
import org.springframework.stereotype.Component
import org.springframework.web.util.UriComponentsBuilder

@Component
class OAuth2AuthenticationSuccessHandler(
    private val oauthServiceProvider: ObjectProvider<OAuthService>,
    private val oauthLinkCookieService: OAuthLinkCookieService,
    private val cookieProvider: CookieProvider,
) : AuthenticationSuccessHandler {
    @Value("\${custom.oauth.frontend-callback-url:http://localhost:3000/oauth/callback}")
    private val frontendCallbackUrl: String? = null

    @Throws(IOException::class, ServletException::class)
    override fun onAuthenticationSuccess(
        request: HttpServletRequest,
        response: HttpServletResponse,
        authentication: Authentication,
    ) {
        if (authentication !is OAuth2AuthenticationToken || authentication.principal !is CustomOAuth2User) {
            response.sendRedirect(frontendRedirect("error", "UNSUPPORTED_OAUTH_PROVIDER"))
            return
        }

        try {
            val oauthUser = authentication.principal as CustomOAuth2User
            val provider: OAuthProvider = oauthUser.oauthUserInfo.provider
            var linkRequest = oauthLinkCookieService.get(request)

            if (linkRequest != null && linkRequest.provider == provider) {
                linkRequest = null
            }

            oauthLinkCookieService.clear(response)
            if (linkRequest != null) {
                oauthServiceProvider.getObject()!!.link(oauthUser.oauthUserInfo, linkRequest.userId)
                response.sendRedirect(frontendRedirect("success", "link_success"))
                return
            }

            if (oauthUser.status == OAuthLoginStatus.EMAIL_CONFLICT) {
                response.sendRedirect(
                    frontendRedirect(
                        "error",
                        "OAUTH_EMAIL_CONFLICT",
                        provider.pathName(),
                        oauthUser.oauthUserInfo.email,
                    ),
                )
                return
            }

            val tokens =
                oauthServiceProvider.getObject()!!.loginOrCreate(oauthUser.oauthUserInfo, tokenMetadata(request))
            cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken)
            response.sendRedirect(frontendRedirect("success", "login_success"))
        } catch (e: CustomException) {
            oauthLinkCookieService.clear(response)
            response.sendRedirect(frontendRedirect("error", e.errorCode.name))
        }
    }

    private fun frontendRedirect(
        result: String,
        status: String,
        provider: String? = null,
        email: String? = null,
    ): String {
        val builder =
            UriComponentsBuilder
                .fromUriString(frontendCallbackUrl!!)
                .queryParam("result", result)
                .queryParam("status", status)
        if (provider != null) {
            builder.queryParam("provider", provider)
        }
        if (email != null) {
            builder.queryParam("email", email)
        }
        return builder.build().encode().toUriString()
    }

    private fun tokenMetadata(request: HttpServletRequest): RefreshTokenMetadata =
        RefreshTokenMetadata(request.getHeader("User-Agent"), request.remoteAddr)
}
