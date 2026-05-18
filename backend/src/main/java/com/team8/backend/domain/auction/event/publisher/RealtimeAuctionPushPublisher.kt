package com.team8.backend.domain.auction.event.publisher

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import org.springframework.stereotype.Component


@Component
class RealtimeAuctionPushPublisher(
    private val broadcaster: RealtimeBroadcaster,
) : AuctionPushPublisher {

    override fun publish(event: AuctionEvent) =
        broadcaster.broadcast(
            event.auctionId,
            auctionClosed(event),
        )
}