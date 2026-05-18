package com.team8.backend.global.realtime.event

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.bid.event.BidEvent

/**
 * SSE · STOMP 공통 이벤트 래퍼
 */
data class RealtimeEvent(@JvmField val type: String, @JvmField val data: Any) {

    companion object {

        @JvmStatic
        fun bidPlaced(event: BidEvent) =
            RealtimeEvent(RealtimeEventType.BID_PLACED.name, event)

        @JvmStatic
        fun auctionClosed(event: AuctionEvent) =
            RealtimeEvent(
                RealtimeEventType.AUCTION_CLOSED.name,
                mapOf("auctionId" to event.auctionId)
            )
    }
}