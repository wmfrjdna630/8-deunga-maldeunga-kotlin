package com.team8.backend.global.realtime;

import com.team8.backend.domain.bid.event.BidEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/**
 * WebSocket(STOMP) 브로드캐스트의 핵심 계약을 검증하는 테스트.

 * 프론트엔드는 `/topic/auction/{auctionId}` 채널을 구독하므로,
 * 서버의 publish 경로가 변경되면 실시간 이벤트를 수신하지 못합니다.

 * 따라서 목적지(destination) 규칙이 변경되었을 때
 * 테스트가 즉시 실패하도록 보호 역할을 합니다.
 */

@ExtendWith(MockitoExtension.class)
@DisplayName("WsAuctionRealtimeBroadcaster")
class WsAuctionRealtimeBroadcasterTest {

    //입찰이벤트 더미데이터
    BidEvent bid = new BidEvent(
            99L, 5000L, 7L, "2026-01-01T00:00:00", "nick"
    );

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private WsAuctionRealtimeBroadcaster broadcaster;

    @Test
    @DisplayName("convertAndSend 대상은 /topic/auction/{auctionId}")
    void sendsToTopicPerAuctionId() {
        AuctionRealtimeEvent evt = AuctionRealtimeEvent.bidPlaced(bid);

        broadcaster.broadcast(5L, evt);

        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/auction/5"), payload.capture());
        assertThat(payload.getValue()).isSameAs(evt);
    }
}
