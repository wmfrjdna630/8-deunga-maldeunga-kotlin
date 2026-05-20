package com.team8.backend.global.sse

import com.team8.backend.global.security.anonymousToken.AnonymousAccessLimitService
import com.team8.backend.global.security.anonymousToken.AnonymousService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@RestController
@RequestMapping("/api/sse/auction")
class AuctionSseController(
    private val registry: AuctionSseEmitterRegistry,
    private val anonymousService: AnonymousService,
    private val accessLimitService: AnonymousAccessLimitService,
) {
    @GetMapping("/{auctionId}")
    fun connect(
        @PathVariable auctionId: Long,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): SseEmitter {
        val authentication =
            SecurityContextHolder.getContext().authentication

        // 로그인 여부- 익명사용자 인증사용자 구분
        val isAuthenticated =
            authentication != null &&
                authentication.isAuthenticated &&
                authentication.principal != "anonymousUser"

        val requesterId =
            if (isAuthenticated) {
                // 로그인 사용자
                authentication.name
            } else {
                // 비로그인 사용자
                // anon_token 조회 또는 신규 생성
                val anonymousToken = anonymousService.getOrCreateAnonymousToken(request, response)

                // 토큰에서 anonymousId 추출
                val anonymousId = anonymousService.extractAnonymousId(anonymousToken)

                anonymousId
            }

        accessLimitService.validateRequest(requesterId)
        accessLimitService.increaseSseConnection(requesterId)

        // emitter timeout 1시간
        val emitter = SseEmitter(60 * 60 * 1000L)
        // 경매별 emitter 저장
        registry.save(auctionId, emitter)

        // 연결 완료 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onCompletion {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(requesterId)
        }

        // 타임아웃 발생 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onTimeout {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(requesterId)
        }

        // 에러 발생 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onError {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(requesterId)
        }

        runCatching {
            // 최초 연결 이벤트 전송
            emitter.send(
                SseEmitter
                    .event()
                    .name("connect")
                    .comment("keep-alive")
                    .data("connected"),
            )
        }.onFailure {
            // 전송 실패 시 emitter 제거 & 익명id당 연결 수 감소
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(requesterId)
        }

        return emitter
    }
}
