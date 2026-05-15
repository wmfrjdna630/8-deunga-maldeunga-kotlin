package com.team8.backend.domain.bid.event;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.mockito.Mockito.verify;

/**
 * 스프링 컨텍스트 없이 {@link BidEventListener}만 검증합니다.
 * Kotlin으로 리스너를 data class/함수형으로 옮길 때도 “퍼블리셔 한 번 호출” 계약이 바뀌면 이 테스트가 먼저 깨집니다.
 * (전체 통합은 {@link BidEventListenerSpringTest} 참고)
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BidEventListener (순수 단위)")
class BidEventListenerUnitTest {

    @Mock
    private BidPushPublisher bidPushPublisher;

    @InjectMocks
    private BidEventListener listener;

    @Test
    @DisplayName("handle(BidEvent) → bidPushPublisher.publish 동일 인스턴스 전달")
    void handle_delegatesToPublisher() {
        BidEvent event = new BidEvent(3L, 1500L, 9L, LocalDateTime.now().toString(), "입찰자");

        listener.handle(event);

        verify(bidPushPublisher).publish(event);
    }
}
