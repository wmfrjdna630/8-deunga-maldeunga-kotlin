package com.team8.backend.global.sse

import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@Component
class AuctionSseEmitterRegistry {
    private val emitters = ConcurrentHashMap<Long, MutableSet<SseEmitter>>()

    fun save(
        auctionId: Long,
        emitter: SseEmitter,
    ) {
        emitters
            .computeIfAbsent(auctionId) {
                ConcurrentHashMap.newKeySet()
            }.add(emitter)
    }

    fun get(auctionId: Long): Set<SseEmitter> = emitters[auctionId].orEmpty()

    fun remove(
        auctionId: Long,
        emitter: SseEmitter,
    ) {
        val emitterSet = emitters[auctionId] ?: return

        emitterSet.remove(emitter)

        if (emitterSet.isEmpty()) {
            emitters.remove(auctionId)
        }
    }

    fun clear() {
        emitters.clear()
    }
}
