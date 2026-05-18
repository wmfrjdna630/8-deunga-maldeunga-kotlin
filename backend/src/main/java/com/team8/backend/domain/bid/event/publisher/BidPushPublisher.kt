package com.team8.backend.domain.bid.event.publisher

import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.publisher.PushPublisher

interface BidPushPublisher : PushPublisher<BidEvent>
