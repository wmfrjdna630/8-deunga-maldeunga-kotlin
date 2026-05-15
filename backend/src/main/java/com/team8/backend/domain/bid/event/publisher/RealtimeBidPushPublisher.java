package com.team8.backend.domain.bid.event.publisher;

import com.team8.backend.domain.bid.event.BidEvent;
import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class RealtimeBidPushPublisher implements BidPushPublisher {

    private final AuctionRealtimeBroadcaster broadcaster;

    @Override
    public void publish(BidEvent event) {
        broadcaster.broadcast(event.getAuctionId(), AuctionRealtimeEvent.bidPlaced(event));
    }
}
