package com.team8.backend.domain.bid.event

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import com.team8.backend.domain.bid.event.publisher.RealtimeBidPushPublisher
import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import com.team8.backend.global.realtime.event.RealtimeEvent
import com.team8.backend.global.realtime.event.RealtimeEventType
import java.time.LocalDateTime
import java.util.Map
import java.util.concurrent.CopyOnWriteArrayList
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * “입찰 도메인 이벤트 발행 → 리스너 → 실시간 퍼블리셔 → 브로드캐스터” 최소 경로를
 * 가벼운 [AnnotationConfigApplicationContext]로 검증합니다.
 * [org.springframework.boot.test.context.SpringBootTest]보다 빠르고,
 * JPA/시큐리티와 무관하게 실시간 입찰 파이프라인만 고립해 Kotlin 이전·병합 회귀를 잡습니다.
 */
@DisplayName("입찰 실시간 파이프라인 (경량 스프링 컨텍스트)")
internal class BidEventRealtimePipelineIntegrationTest {
    /** 테스트 간 공유 레코더이므로 [AfterEach]에서 비웁니다.  */
    internal class RecordingBroadcaster : RealtimeBroadcaster {
        val calls: MutableList<MutableMap.MutableEntry<Long?, RealtimeEvent?>?> =
            CopyOnWriteArrayList<MutableMap.MutableEntry<Long?, RealtimeEvent?>?>()

        override fun broadcast(
            auctionId: Long,
            event: RealtimeEvent,
        ) {
            calls.add(Map.entry<Long?, RealtimeEvent?>(auctionId, event))
        }

        fun clear() {
            calls.clear()
        }
    }

    @Configuration
    @org.springframework.scheduling.annotation.EnableAsync
    internal class MinimalBidRealtimeConfig {
        @Bean
        fun auctionRealtimeBroadcaster(): RealtimeBroadcaster = RECORDER

        @Bean
        fun bidPushPublisher(broadcaster: RealtimeBroadcaster): BidPushPublisher = RealtimeBidPushPublisher(broadcaster)

        @Bean
        fun bidEventListener(bidPushPublisher: BidPushPublisher): BidEventListener = BidEventListener(bidPushPublisher)
    }

    @AfterEach
    fun tearDown() {
        RECORDER.clear()
    }

    @Test
    @DisplayName("ApplicationContext.publishEvent(BidEvent) → BID_PLACED 브로드캐스트")
    fun publishBidEvent_runsRealtimePublisherChain() {
        val bidEvent = BidEvent(11L, 7777L, 5L, LocalDateTime.now().toString(), "닉")

        AnnotationConfigApplicationContext(MinimalBidRealtimeConfig::class.java).use { ctx ->
            // 리스너 빈이 등록된 상태에서만 스프링 이벤트가 @EventListener로 전달됩니다.
            ctx.publishEvent(bidEvent)
        }

        org.awaitility.Awaitility
            .await()
            .atMost(java.time.Duration.ofSeconds(3))
            .untilAsserted {
                org.assertj.core.api.Assertions
                    .assertThat(RECORDER.calls)
                    .hasSize(1)
            }

        Assertions
            .assertThat(RECORDER.calls[0]?.key)
            .isEqualTo(11L)

        Assertions
            .assertThat(RECORDER.calls[0]?.value?.type)
            .isEqualTo(RealtimeEventType.BID_PLACED.name)

        Assertions
            .assertThat(RECORDER.calls[0]?.value?.data)
            .isSameAs(bidEvent)
    }

    companion object {
        private val RECORDER = RecordingBroadcaster()
    }
}
