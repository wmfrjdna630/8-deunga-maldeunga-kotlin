package com.team8.backend.global.realtime.broadcaster

import com.team8.backend.global.realtime.event.RealtimeEvent
import com.team8.backend.global.sse.AuctionSsePublisher

class SseRealtimeBroadcaster(
    private val ssePublisher: AuctionSsePublisher,
) : RealtimeBroadcaster {
    override fun broadcast(
        auctionId: Long,
        event: RealtimeEvent,
    ) {
        // ssePublisher: 실제 SSE 전송을 담당하는 publisher
        // 특정 경매방(auctionId)에 SSE 이벤트 전송
        ssePublisher.publish(auctionId, event)
    }
}
