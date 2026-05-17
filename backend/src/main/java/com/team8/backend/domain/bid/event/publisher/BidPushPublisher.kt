package com.team8.backend.domain.bid.event.publisher

import com.team8.backend.domain.bid.event.BidEvent

interface BidPushPublisher {
    fun publish(event: BidEvent)
}