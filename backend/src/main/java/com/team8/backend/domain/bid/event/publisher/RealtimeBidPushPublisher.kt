package com.team8.backend.domain.bid.event.publisher

import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster
import com.team8.backend.global.realtime.AuctionRealtimeEvent.Companion.bidPlaced
import org.springframework.stereotype.Component

@Component
class RealtimeBidPushPublisher(
    private val broadcaster: AuctionRealtimeBroadcaster,
) : BidPushPublisher {

    override fun publish(event: BidEvent) =
        broadcaster.broadcast(
            event.auctionId,
            bidPlaced(event),
        )
}