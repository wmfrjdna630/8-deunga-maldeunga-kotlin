package com.team8.backend.domain.user.controller

import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.request.SignupRequest
import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.dto.response.UserMeResponse
import com.team8.backend.domain.user.dto.response.UserMeResponse.Companion.from
import com.team8.backend.domain.user.service.RefreshTokenMetadata
import com.team8.backend.domain.user.service.UserService
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.global.util.CookieProvider
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/users")
class UserController(
    private val userService: UserService,
    private val cookieProvider: CookieProvider,
) {
    @PostMapping("/signup")
    fun signup(
        @RequestBody @Valid request: SignupRequest,
    ): ResponseEntity<ApiResponse<Unit>> {
        userService.join(request.email, request.password, request.nickname, request.address)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success())
    }

    @PostMapping("/login")
    fun login(
        @RequestBody @Valid request: LoginRequest,
        httpRequest: HttpServletRequest,
        response: HttpServletResponse,
    ): ApiResponse<LoginResponse> {
        val tokens = userService.login(request.email, request.password, tokenMetadata(httpRequest))
        cookieProvider.clearHttpOnlyCookie(response, "anon_token")
        cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken)
        return ApiResponse.success(LoginResponse(tokens.accessToken))
    }

    @PostMapping("/refresh")
    fun refresh(
        @CookieValue(name = "refreshToken") refreshToken: String,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): ApiResponse<LoginResponse> {
        val tokens = userService.refresh(refreshToken, tokenMetadata(request))
        cookieProvider.setRefreshTokenCookie(response, tokens.refreshToken)
        return ApiResponse.success(LoginResponse(tokens.accessToken))
    }

    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/logout")
    fun logout(
        @CookieValue(name = "refreshToken", required = false) refreshToken: String?,
        response: HttpServletResponse,
    ): ApiResponse<Unit> {
        userService.logout(refreshToken)
        cookieProvider.clearRefreshTokenCookie(response)
        return ApiResponse.success()
    }

    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me")
    fun getMe(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ApiResponse<UserMeResponse> = ApiResponse.success(from(userService.getMe(userDetails)))

    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @PutMapping("/me")
    fun updateMyInfo(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @RequestBody @Valid request: UserMeUpdateRequest,
    ): ApiResponse<UserMeResponse> = ApiResponse.success(userService.updateMyInfo(userDetails, request))

    private fun tokenMetadata(request: HttpServletRequest): RefreshTokenMetadata =
        RefreshTokenMetadata(request.getHeader("User-Agent"), request.remoteAddr)
}
