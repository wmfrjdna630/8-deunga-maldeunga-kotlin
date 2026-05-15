package com.team8.backend.domain.bid.event;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import com.team8.backend.domain.bid.event.publisher.RealtimeBidPushPublisher;
import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.AuctionRealtimeEvent;
import com.team8.backend.global.realtime.RealtimeAuctionEventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * “입찰 도메인 이벤트 발행 → 리스너 → 실시간 퍼블리셔 → 브로드캐스터” 최소 경로를
 * 가벼운 {@link AnnotationConfigApplicationContext}로 검증합니다.
 * <p>
 * {@link org.springframework.boot.test.context.SpringBootTest}보다 빠르고,
 * JPA/시큐리티와 무관하게 실시간 입찰 파이프라인만 고립해 Kotlin 이전·병합 회귀를 잡습니다.
 */
@DisplayName("입찰 실시간 파이프라인 (경량 스프링 컨텍스트)")
class BidEventRealtimePipelineIntegrationTest {

    /** 테스트 간 공유 레코더이므로 {@link AfterEach}에서 비웁니다. */
    static final class RecordingBroadcaster implements AuctionRealtimeBroadcaster {

        final List<Map.Entry<Long, AuctionRealtimeEvent>> calls = new CopyOnWriteArrayList<>();

        @Override
        public void broadcast(Long auctionId, AuctionRealtimeEvent event) {
            calls.add(Map.entry(auctionId, event));
        }

        void clear() {
            calls.clear();
        }
    }

    private static final RecordingBroadcaster RECORDER = new RecordingBroadcaster();

    @Configuration
    static class MinimalBidRealtimeConfig {

        @Bean
        AuctionRealtimeBroadcaster auctionRealtimeBroadcaster() {
            return RECORDER;
        }

        @Bean
        BidPushPublisher bidPushPublisher(AuctionRealtimeBroadcaster broadcaster) {
            return new RealtimeBidPushPublisher(broadcaster);
        }

        @Bean
        BidEventListener bidEventListener(BidPushPublisher bidPushPublisher) {
            return new BidEventListener(bidPushPublisher);
        }
    }

    @AfterEach
    void tearDown() {
        RECORDER.clear();
    }

    @Test
    @DisplayName("ApplicationContext.publishEvent(BidEvent) → BID_PLACED 브로드캐스트")
    void publishBidEvent_runsRealtimePublisherChain() {
        BidEvent bidEvent = new BidEvent(11L, 7777L, 5L, LocalDateTime.now().toString(), "닉");

        try (AnnotationConfigApplicationContext ctx =
                     new AnnotationConfigApplicationContext(MinimalBidRealtimeConfig.class)) {
            // 리스너 빈이 등록된 상태에서만 스프링 이벤트가 @EventListener로 전달됩니다.
            ctx.publishEvent(bidEvent);
        }

        assertThat(RECORDER.calls).hasSize(1);
        assertThat(RECORDER.calls.get(0).getKey()).isEqualTo(11L);
        assertThat(RECORDER.calls.get(0).getValue().type()).isEqualTo(RealtimeAuctionEventType.BID_PLACED.name());
        assertThat(RECORDER.calls.get(0).getValue().data()).isSameAs(bidEvent);

    }
}
