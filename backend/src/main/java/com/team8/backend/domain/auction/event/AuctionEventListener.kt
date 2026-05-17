package com.team8.backend.domain.auction.event

import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster
import com.team8.backend.global.realtime.AuctionRealtimeEvent.Companion.auctionClosed
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
class AuctionEventListener(
    private val realtimeBroadcaster: AuctionRealtimeBroadcaster
) {

    @EventListener
    fun handleAuctionEvent(event: AuctionEvent) {
        runCatching {
            realtimeBroadcaster.broadcast(
                event.auctionId,
                auctionClosed(event.auctionId),
            )
        }.onFailure {
            log.error("[AuctionEventListener] 메시지 전송 실패", it)
        }
    }
    companion object {
        private val log = LoggerFactory.getLogger(AuctionEventListener::class.java)
    }
}