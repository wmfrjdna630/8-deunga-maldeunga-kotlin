package com.team8.backend.domain.oauth.controller;

import com.team8.backend.domain.oauth.dto.OAuthLinkStartResponse;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.domain.oauth.service.OAuthLinkCookieService;
import com.team8.backend.global.response.ApiResponse;
import com.team8.backend.global.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/oauth")
@RequiredArgsConstructor
public class OAuthController {

    private final OAuthLinkCookieService oauthLinkCookieService;

    @PostMapping("/{provider}/link/start")
    public ResponseEntity<ApiResponse<OAuthLinkStartResponse>> startLink(
            @PathVariable String provider,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletResponse response
    ) {
        OAuthProvider oauthProvider = OAuthProvider.from(provider);
        oauthLinkCookieService.set(response, oauthProvider, userDetails.getUserId());
        return ResponseEntity.ok(ApiResponse.success(new OAuthLinkStartResponse(authorizationUrl(oauthProvider))));
    }

    private String authorizationUrl(OAuthProvider provider) {
        return "/oauth2/authorization/" + provider.pathName();
    }
}
