package com.team8.backend.domain.oauth.controller

import com.team8.backend.domain.oauth.dto.OAuthLinkStartResponse
import com.team8.backend.domain.oauth.entity.OAuthProvider
import com.team8.backend.domain.oauth.service.OAuthLinkCookieService
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.security.CustomUserDetails
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/oauth")
class OAuthController(
    private val oauthLinkCookieService: OAuthLinkCookieService
) {
    @PostMapping("/{provider}/link/start")
    fun startLink(
        @PathVariable provider: String,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        response: HttpServletResponse
    ): ResponseEntity<ApiResponse<OAuthLinkStartResponse>> {
        val oauthProvider = OAuthProvider.from(provider)
        oauthLinkCookieService.set(response, oauthProvider, userDetails.userId)
        return ResponseEntity.ok(
            ApiResponse.success(
                OAuthLinkStartResponse(authorizationUrl(oauthProvider))
            )
        )
    }

    private fun authorizationUrl(provider: OAuthProvider): String {
        return "/oauth2/authorization/" + provider.pathName()
    }
}
