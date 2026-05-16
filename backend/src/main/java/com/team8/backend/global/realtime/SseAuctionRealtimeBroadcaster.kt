package com.team8.backend.global.realtime

import com.team8.backend.global.sse.AuctionSsePublisher

class SseAuctionRealtimeBroadcaster(private val ssePublisher: AuctionSsePublisher) : AuctionRealtimeBroadcaster {

    override fun broadcast(auctionId: Long, event: AuctionRealtimeEvent) {
        // ssePublisher: 실제 SSE 전송을 담당하는 publisher
        // 특정 경매방(auctionId)에 SSE 이벤트 전송
        ssePublisher.publish(auctionId, event)
    }
}