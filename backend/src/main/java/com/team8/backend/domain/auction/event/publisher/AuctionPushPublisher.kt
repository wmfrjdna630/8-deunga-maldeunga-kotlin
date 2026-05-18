package com.team8.backend.domain.auction.event.publisher

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.global.realtime.publisher.PushPublisher

interface AuctionPushPublisher : PushPublisher<AuctionEvent>
