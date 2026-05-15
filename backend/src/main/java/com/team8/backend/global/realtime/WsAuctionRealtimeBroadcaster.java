package com.team8.backend.global.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@RequiredArgsConstructor // final 필드를 기반으로 생성자 자동 생성
public class WsAuctionRealtimeBroadcaster implements AuctionRealtimeBroadcaster {

    // STOMP(WebSocket) 메시지 전송 객체
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public void broadcast(Long auctionId, AuctionRealtimeEvent event) {

        // 특정 경매방(topic)에 실시간 이벤트 브로드캐스팅
        // 예: /topic/auction/1
        messagingTemplate.convertAndSend(
                "/topic/auction/" + auctionId,
                event
        );
    }
}