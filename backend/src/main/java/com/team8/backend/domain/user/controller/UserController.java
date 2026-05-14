package com.team8.backend.domain.user.controller;

import com.team8.backend.domain.user.dto.request.LoginRequest;
import com.team8.backend.domain.user.dto.request.SignupRequest;
import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest;
import com.team8.backend.domain.user.dto.response.LoginResponse;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.dto.response.UserMeResponse;
import com.team8.backend.domain.user.service.RefreshTokenMetadata;
import com.team8.backend.domain.user.service.UserService;
import com.team8.backend.global.response.ApiResponse;
import com.team8.backend.global.security.CustomUserDetails;
import com.team8.backend.global.util.CookieProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CookieProvider cookieProvider;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<Void>> signup(@RequestBody @Valid SignupRequest request) {
        userService.join(request.email(), request.password(), request.nickname(), request.address());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(null));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(
            @RequestBody @Valid LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        TokenPair tokens = userService.login(request.email(), request.password(), tokenMetadata(httpRequest));
        cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken());
        return ApiResponse.success(new LoginResponse(tokens.accessToken()));
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(
            @CookieValue(name = "refreshToken") String refreshToken,
            HttpServletRequest request,
            HttpServletResponse response) {
        TokenPair tokens = userService.refresh(refreshToken, tokenMetadata(request));
        cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken());
        return ApiResponse.success(new LoginResponse(tokens.accessToken()));
    }

    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response) {
        userService.logout(refreshToken);
        cookieProvider.clearRefreshTokenCookie(response);
        return ApiResponse.success(null);
    }

    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public ApiResponse<UserMeResponse> getMe(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(UserMeResponse.from(userService.getMe(userDetails)));
    }

    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @PutMapping("/me")
    public ApiResponse<UserMeResponse> updateMyInfo(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody UserMeUpdateRequest request
    ) {
        return ApiResponse.success(userService.updateMyInfo(userDetails, request));
    }

    private RefreshTokenMetadata tokenMetadata(HttpServletRequest request) {
        return new RefreshTokenMetadata(request.getHeader("User-Agent"), request.getRemoteAddr());
    }
}
