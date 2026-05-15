package com.team8.backend.global.sse;

import com.team8.backend.domain.bid.event.BidEvent;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Set;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuctionSsePublisher")
class AuctionSsePublisherTest {

    @Mock
    private AuctionSseEmitterRegistry registry;

    @Mock
    private SseEmitter emitter;

    @InjectMocks
    private AuctionSsePublisher publisher;

    @Test
    @DisplayName("모든 emitter 에 이벤트 전송")
    void publishToAllEmitters() throws Exception {


        BidEvent bid = new BidEvent(
                99L,
                5000L,
                7L,
                "2026-01-01T00:00:00",
                "nick"
        );

        when(registry.get(1L))
                .thenReturn(Set.of(emitter));

        AuctionRealtimeEvent event =
                AuctionRealtimeEvent.bidPlaced(bid);

        publisher.publish(1L, event);

        verify(emitter, times(1))
                .send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    @DisplayName("send 실패 시 dead emitter 제거")
    void removeDeadEmitterWhenSendFails() throws Exception {

        when(registry.get(8L))
                .thenReturn(Set.of(emitter));

        doThrow(new IllegalStateException("broken pipe"))
                .when(emitter)
                .send(any(SseEmitter.SseEventBuilder.class));

        publisher.publish(
                8L,
                AuctionRealtimeEvent.auctionClosed(8L)
        );

        verify(registry)
                .remove(8L, emitter);
    }
}