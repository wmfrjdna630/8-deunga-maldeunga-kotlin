package com.team8.backend.global.config

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher
import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import com.team8.backend.global.realtime.broadcaster.SseRealtimeBroadcaster
import com.team8.backend.global.realtime.broadcaster.WsRealtimeBroadcaster
import com.team8.backend.global.sse.AuctionSseEmitterRegistry
import com.team8.backend.global.sse.AuctionSsePublisher
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.getBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.assertj.AssertableApplicationContext
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.messaging.support.ExecutorSubscribableChannel

/**
 * 애플리케이션 전체를 기동하지 않고 [RealtimeConfig]만 최소 의존성과 함께 검증합니다.
 *
 *  * YAML `realtime.type`과 실제 주입 구현체의 대응이 풀스택 테스트보다 빠르게 검증됩니다.
 *  * 코틀린 전환 시에도 동일한 스프링 설정 클래스를 import 하면 이 테스트를 그대로 유지할 수 있습니다.
 *
 */
@DisplayName("RealtimeConfig (ApplicationContext 슬라이스)")
internal class RealtimeConfigContextTest {
    private val runner =
        ApplicationContextRunner()
            .withUserConfiguration(MinimalRealtimeHarnessConfig::class.java)

    /**
     * 실제 앱의 JPA·시큐리티 없이 SSE 발행·STOMP 템플릿만 주입합니다.
     */
    @Configuration
    @Import(RealtimeConfig::class)
    @EnableConfigurationProperties(RealtimeProperties::class)
    internal class MinimalRealtimeHarnessConfig {
        @Bean
        fun auctionSseEmitterRegistry() = AuctionSseEmitterRegistry()

        @Bean
        fun auctionSsePublisher(registry: AuctionSseEmitterRegistry) = AuctionSsePublisher(registry)

        @Bean
        fun simpMessagingTemplate() =
            SimpMessagingTemplate(
                ExecutorSubscribableChannel(Executors.newSingleThreadExecutor()),
            )
    }

    @Test
    @DisplayName("realtime.type=sse → AuctionRealtimeBroadcaster는 SSE 구현체")
    fun whenSse_thenBroadcasterIsSseImplementation() {
        runner
            .withPropertyValues("realtime.type=sse")
            .run { ctx: AssertableApplicationContext ->
                assertThat(ctx).hasSingleBean(RealtimeBroadcaster::class.java)
                assertThat(ctx.getBean<RealtimeBroadcaster>())
                    .isInstanceOf(SseRealtimeBroadcaster::class.java)
                assertThat(ctx).hasSingleBean(BidPushPublisher::class.java)
            }
    }

    @Test
    @DisplayName("realtime.type=websocket → AuctionRealtimeBroadcaster는 STOMP 구현체")
    fun whenWebsocket_thenBroadcasterIsStompImplementation() {
        runner
            .withPropertyValues("realtime.type=websocket")
            .run { ctx: AssertableApplicationContext ->
                assertThat(ctx.getBean<RealtimeBroadcaster>())
                    .isInstanceOf(WsRealtimeBroadcaster::class.java)
            }
    }

    @Test
    @DisplayName("레거시 별칭 WS → 웹소켓 구현체 선택")
    fun whenWsAlias_thenWebsocketImplementation() {
        runner
            .withPropertyValues("realtime.type=WS")
            .run { ctx: AssertableApplicationContext ->
                assertThat(ctx.getBean<RealtimeBroadcaster>())
                    .isInstanceOf(WsRealtimeBroadcaster::class.java)
            }
    }
}
