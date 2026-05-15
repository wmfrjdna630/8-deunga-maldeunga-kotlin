package com.team8.backend.global.config;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import com.team8.backend.domain.bid.event.publisher.RealtimeBidPushPublisher;
import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.SseAuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.WsAuctionRealtimeBroadcaster;
import com.team8.backend.global.sse.AuctionSsePublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.SimpMessagingTemplate;

@Configuration // 실시간 통신 관련 Bean 설정 클래스
public class RealtimeConfig {

    @Bean // AuctionRealtimeBroadcaster Bean 등록
    public AuctionRealtimeBroadcaster broadcaster(

            RealtimeProperties properties, // 현재 실시간 통신 모드(SSE/WebSocket) 설정값
            AuctionSsePublisher ssePublisher, // SSE 이벤트 전송 객체
            SimpMessagingTemplate messagingTemplate // WebSocket(STOMP) 메시지 전송 객체
    ) {

        // 설정값이 websocket이면 STOMP(WebSocket) 기반 broadcaster 생성
        if (properties.isWebsocketMode()) {
            return new WsAuctionRealtimeBroadcaster(messagingTemplate);
        }

        // 기본적으로 SSE 기반 broadcaster 생성
        return new SseAuctionRealtimeBroadcaster(ssePublisher);
    }

    @Bean // BidPushPublisher Bean 등록
    public BidPushPublisher bidPushPublisher(
            AuctionRealtimeBroadcaster auctionRealtimeBroadcaster // 현재 선택된 broadcaster 주입
    ) {

        // 입찰 이벤트 발생 시 실시간 브로드캐스팅 수행 객체 생성
        return new RealtimeBidPushPublisher(auctionRealtimeBroadcaster);
    }
}