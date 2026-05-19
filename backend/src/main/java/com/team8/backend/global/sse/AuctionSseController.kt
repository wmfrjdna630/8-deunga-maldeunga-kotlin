package com.team8.backend.global.sse

import com.team8.backend.global.security.anonymousToken.AnonymousAccessLimitService
import com.team8.backend.global.security.anonymousToken.AnonymousService
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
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
        // anon_token 조회 또는 신규 생성
        val anonymousToken = anonymousService.getOrCreateAnonymousToken(request, response)

        // 토큰에서 anonymousId 추출
        val anonymousId = anonymousService.extractAnonymousId(anonymousToken)

        // 요청 횟수 제한 검증
        accessLimitService.validateRequest(
            anonymousId,
        )

        // SSE 연결 수 증가
        accessLimitService.increaseSseConnection(
            anonymousId,
        )

        // SSE 연결 로그 출력
        println("[SSE] anonymousId=$anonymousId connected")

        val emitter = SseEmitter(Long.MAX_VALUE)

        // 경매별 emitter 저장
        registry.save(auctionId, emitter)

        // 연결 완료 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onCompletion {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(anonymousId)
        }

        // 타임아웃 발생 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onTimeout {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(anonymousId)
        }

        // 에러 발생 시 emitter 제거 & 익명id당 연결 수 감소
        emitter.onError {
            registry.remove(auctionId, emitter)
            accessLimitService.decreaseSseConnection(anonymousId)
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
            accessLimitService.decreaseSseConnection(anonymousId)
        }

        return emitter
    }
}
