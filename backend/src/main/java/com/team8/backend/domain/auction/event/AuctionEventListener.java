package com.team8.backend.domain.auction.event;

import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuctionEventListener {
    // 입찰 이벤트 발생시, 입찰 내용 브로드캐스팅 발동

    // 실시간 입찰내용 브로드 캐스터 (SSE와 WS 둘다 호환 가능)
    private final AuctionRealtimeBroadcaster realtimeBroadcaster;

    @EventListener
    public void handleAuctionEvent(AuctionEvent event) {
        try {
            realtimeBroadcaster.broadcast(
                    event.getAuctionId(),
                    AuctionRealtimeEvent.auctionClosed(event.getAuctionId())
            );
        } catch (Exception e) {
            log.error("[AuctionEventListener] 메시지 전송 실패", e);
        }
    }
}