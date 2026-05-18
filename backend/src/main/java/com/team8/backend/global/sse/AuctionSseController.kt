package com.team8.backend.global.sse

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@RestController
@RequestMapping("/api/sse/auction")
class AuctionSseController(
    private val registry: AuctionSseEmitterRegistry,
) {
    @GetMapping("/{auctionId}")
    fun connect(
        @PathVariable auctionId: Long,
    ): SseEmitter {
        val emitter = SseEmitter(Long.MAX_VALUE)

        registry.save(auctionId, emitter)

        emitter.onCompletion {
            registry.remove(auctionId, emitter)
        }

        emitter.onTimeout {
            registry.remove(auctionId, emitter)
        }

        emitter.onError {
            registry.remove(auctionId, emitter)
        }

        runCatching {
            emitter.send(
                SseEmitter
                    .event()
                    .name("connect")
                    .comment("keep-alive")
                    .data("connected"),
            )
        }.onFailure {
            registry.remove(auctionId, emitter)
        }

        return emitter
    }
}
