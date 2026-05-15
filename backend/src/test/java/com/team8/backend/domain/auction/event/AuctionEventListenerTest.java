package com.team8.backend.domain.auction.event;

import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import com.team8.backend.global.realtime.RealtimeAuctionEventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

/**
 * 도메인 {@link AuctionEvent}(경매 ID)가 실시간 레이어의 {@link AuctionRealtimeEvent}로
 * 어떻게 매핑되는지 고정합니다. 병합 시 리스너만 바뀌면 이 테스트가 깨집니다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuctionEventListener (경매 종료 → AUCTION_CLOSED)")
class AuctionEventListenerTest {

    @Mock
    private AuctionRealtimeBroadcaster broadcaster;

    @InjectMocks
    private AuctionEventListener listener;

    @Test
    @DisplayName("도메인 경매 이벤트 수신 시 해당 경매 ID로 AUCTION_CLOSED 브로드캐스트")
    void handleAuctionEvent_broadcastsAuctionClosed() {
        AuctionEvent domainEvent = new AuctionEvent(77L);

        listener.handleAuctionEvent(domainEvent);

        ArgumentCaptor<AuctionRealtimeEvent> captor = ArgumentCaptor.forClass(AuctionRealtimeEvent.class);
        verify(broadcaster).broadcast(eq(77L), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(RealtimeAuctionEventType.AUCTION_CLOSED.name());
        assertThat(captor.getValue().data()).isInstanceOf(java.util.Map.class);
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> body = (java.util.Map<String, Object>) captor.getValue().data();
        assertThat(body).containsEntry("auctionId", 77L);
    }

    @Test
    @DisplayName("브로드캐스트 실패 시에도 스프링 이벤트 리스너가 예외를 밖으로 던지지 않음")
    void handleAuctionEvent_doesNotPropagateBroadcasterFailure() {
        doThrow(new RuntimeException("downstream failure"))
                .when(broadcaster).broadcast(anyLong(), any());

        assertDoesNotThrow(() -> listener.handleAuctionEvent(new AuctionEvent(1L)));
    }
}
