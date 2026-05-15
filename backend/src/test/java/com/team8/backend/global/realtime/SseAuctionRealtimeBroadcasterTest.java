package com.team8.backend.global.realtime;

import com.team8.backend.global.sse.AuctionSsePublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.verify;

/**
 * SSE 구현체는 {@link AuctionSsePublisher}에만 위임합니다.
 * 코틀린으로 옮길 때도 “한 줄 위임” 구조가 유지되는지 단위 테스트로 고정합니다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SseAuctionRealtimeBroadcaster")
class SseAuctionRealtimeBroadcasterTest {

    @Mock
    private AuctionSsePublisher ssePublisher;

    @InjectMocks
    private SseAuctionRealtimeBroadcaster broadcaster;

    @Test
    @DisplayName("broadcast는 동일 auctionId·이벤트로 SsePublisher.publish 호출")
    void delegatesToSsePublisher() {
        AuctionRealtimeEvent evt = AuctionRealtimeEvent.auctionClosed(8L);

        broadcaster.broadcast(8L, evt);

        verify(ssePublisher).publish(eq(8L), same(evt));
    }
}
