package com.team8.backend.global.realtime;

import com.team8.backend.global.sse.AuctionSsePublisher;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor // final 필드를 기반으로 생성자 자동 생성
public class SseAuctionRealtimeBroadcaster implements AuctionRealtimeBroadcaster {

    // 실제 SSE 전송을 담당하는 publisher
    private final AuctionSsePublisher ssePublisher;

    @Override
    public void broadcast(Long auctionId, AuctionRealtimeEvent event) {

        // 특정 경매방(auctionId)에 SSE 이벤트 전송
        ssePublisher.publish(auctionId, event);
    }
}