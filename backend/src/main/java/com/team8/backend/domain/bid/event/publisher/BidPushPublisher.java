package com.team8.backend.domain.bid.event.publisher;

import com.team8.backend.domain.bid.event.BidEvent;

public interface BidPushPublisher {
    void publish(BidEvent event);
}