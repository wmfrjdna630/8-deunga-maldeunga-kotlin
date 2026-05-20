package com.team8.backend.domain.auction.event

import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class AuctionEventListener(
    private val realtimeBroadcaster: RealtimeBroadcaster,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun handleAuctionEvent(event: AuctionEvent) {
        runCatching {
            realtimeBroadcaster.broadcast(
                event.auctionId,
                auctionClosed(event),
            )
        }.onFailure {
            log.error("[AuctionEventListener] 메시지 전송 실패", it)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(AuctionEventListener::class.java)
    }
}
