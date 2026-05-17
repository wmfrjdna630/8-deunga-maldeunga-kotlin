package com.team8.backend.global.sse

import com.team8.backend.global.realtime.AuctionRealtimeEvent
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@Service
class AuctionSsePublisher(
    private val registry: AuctionSseEmitterRegistry
) {

    fun publish(
        auctionId: Long,
        event: AuctionRealtimeEvent
    ) {
        registry.get(auctionId)
            .forEach { emitter ->
                runCatching {
                    emitter.send(
                        SseEmitter.event()
                            .name("auction")
                            .data(event, MediaType.APPLICATION_JSON)
                    )
                }.onFailure {
                    registry.remove(auctionId, emitter)
                }
            }
    }
}