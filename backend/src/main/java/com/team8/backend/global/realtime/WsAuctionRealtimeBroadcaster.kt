package com.team8.backend.global.realtime

import org.springframework.messaging.simp.SimpMessagingTemplate

class WsAuctionRealtimeBroadcaster(val messagingTemplate: SimpMessagingTemplate) : AuctionRealtimeBroadcaster {
    // STOMP(WebSocket) 메시지 전송 객체

    override fun broadcast(auctionId: Long, event: AuctionRealtimeEvent) {
        // 특정 경매방(topic)에 실시간 이벤트 브로드캐스팅
        // 예: /topic/auction/1

        messagingTemplate.convertAndSend(
            "/topic/auction/$auctionId",
            event
        )
    }
}