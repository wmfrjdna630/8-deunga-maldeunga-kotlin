package com.team8.backend.global.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.global.response.ApiResponse.Companion.error
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletException
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.io.IOException
import org.springframework.http.MediaType
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.util.StringUtils
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthenticationFilter(
    private val jwtProvider: JwtProvider,
) : OncePerRequestFilter() {
    private val objectMapper = ObjectMapper()

    @Throws(ServletException::class, IOException::class)
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        // WebSocket 제외
        if (request.servletPath.startsWith("/ws")) {
            filterChain.doFilter(request, response)
            return
        }

        // sse 제외
        if (request.servletPath.startsWith("/api/sse")) {
            filterChain.doFilter(request, response)
            return
        }

        val token = resolveToken(request)

        if (StringUtils.hasText(token)) {
            if (!jwtProvider.validateToken(token!!)) {
                val errorCode = ErrorCode.UNAUTHORIZED

                response.status = errorCode.httpStatus.value()
                response.contentType = MediaType.APPLICATION_JSON_VALUE
                response.characterEncoding = "UTF-8"
                response.writer.write(
                    objectMapper.writeValueAsString(error(errorCode)),
                )
                return
            }
            val authentication = jwtProvider.getAuthentication(token)
            SecurityContextHolder.getContext().authentication = authentication
        }

        filterChain.doFilter(request, response)
    }

    private fun resolveToken(request: HttpServletRequest): String? {
        val bearerToken = request.getHeader("Authorization")
        if (StringUtils.hasText(bearerToken) && bearerToken!!.startsWith("Bearer ")) {
            return bearerToken.substring(7)
        }
        return null
    }
}
