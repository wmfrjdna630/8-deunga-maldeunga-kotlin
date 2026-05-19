package com.team8.backend.global.security.anonymousToken

import com.team8.backend.global.security.anonymousToken.AnonymousTokenProvider
import com.team8.backend.global.util.CookieProvider
import jakarta.servlet.http.Cookie
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Service

@Service
class AnonymousService(
    private val tokenProvider: AnonymousTokenProvider,
    private val rateLimitService: AnonymousRateLimitService,
) {
    companion object {
        // 익명 사용자 쿠키 이름
        const val COOKIE_NAME = "anon_token"
    }

    // 익명 토큰 조회 또는 신규 생성
    fun getOrCreateAnonymousToken(
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): String {
        val existingToken =
            request.cookies
                ?.firstOrNull {
                    it.name == COOKIE_NAME
                }?.value

        // 기존 토큰이 유효하면 재사용
        if (
            existingToken != null &&
            tokenProvider.validate(existingToken)
        ) {
            return existingToken
        }

        val clientAnonId = extractClientIdentifier(request)

        // anonId 기반 생성 제한 검증
        rateLimitService.validateCreation(clientAnonId)

        val newToken =
            tokenProvider.createAnonymousToken()

        val cookie =
            Cookie(
                COOKIE_NAME,
                newToken,
            )

        // 전체 경로에서 쿠키 사용
        cookie.path = "/"

        // JS 접근 차단
        cookie.isHttpOnly = true

        // HTTPS 환경에서만 전송
        cookie.secure = true

        // 14일 유지
        cookie.maxAge = 60 * 60 * 24 * 14

        response.addCookie(cookie)

        return newToken
    }

    // 클라이언트 브라우저 식별 정보(User-Agent, Fingerprint) 추출
    private fun extractClientIdentifier(request: HttpServletRequest): String {
        val ip =
            request
                .getHeader("X-Forwarded-For")
                ?.split(",")
                ?.first()
                ?.trim() ?: request.remoteAddr

        // 브라우저정보
        val userAgent = request.getHeader("User-Agent") ?: "unknown-user-agent"
        // 디바이스 fingerPrint
        val fingerprint = request.getHeader("X-Device-Fingerprint") ?: "unknown-fingerprint"
        return "$ip:$userAgent:$fingerprint"
    }

    // 토큰에서 anonymousId 추출
    fun extractAnonymousId(token: String): String = tokenProvider.getAnonymousId(token)
}
