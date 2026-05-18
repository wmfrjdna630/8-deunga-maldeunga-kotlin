package com.team8.backend.global.realtime.broadcaster

import com.team8.backend.global.realtime.event.RealtimeEvent
import org.springframework.messaging.simp.SimpMessagingTemplate

class WsRealtimeBroadcaster(
    val messagingTemplate: SimpMessagingTemplate,
) : RealtimeBroadcaster {
    // STOMP(WebSocket) 메시지 전송 객체

    override fun broadcast(
        auctionId: Long,
        event: RealtimeEvent,
    ) {
        // 특정 경매방(topic)에 실시간 이벤트 브로드캐스팅
        // 예: /topic/auction/1

        messagingTemplate.convertAndSend(
            "/topic/auction/$auctionId",
            event,
        )
    }
}
