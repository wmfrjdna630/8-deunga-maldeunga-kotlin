package com.team8.backend.global.config;

import com.team8.backend.domain.bid.event.publisher.BidPushPublisher;
import com.team8.backend.global.realtime.AuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.SseAuctionRealtimeBroadcaster;
import com.team8.backend.global.realtime.WsAuctionRealtimeBroadcaster;
import com.team8.backend.global.sse.AuctionSseEmitterRegistry;
import com.team8.backend.global.sse.AuctionSsePublisher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.support.ExecutorSubscribableChannel;

import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 애플리케이션 전체를 기동하지 않고 {@link RealtimeConfig}만 최소 의존성과 함께 검증합니다.
 * <ul>
 *     <li>YAML {@code realtime.type}과 실제 주입 구현체의 대응이 풀스택 테스트보다 빠르게 검증됩니다.</li>
 *     <li>코틀린 전환 시에도 동일한 스프링 설정 클래스를 import 하면 이 테스트를 그대로 유지할 수 있습니다.</li>
 * </ul>
 */
@DisplayName("RealtimeConfig (ApplicationContext 슬라이스)")
class RealtimeConfigContextTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(MinimalRealtimeHarnessConfig.class);

    /**
     * 실제 앱의 JPA·시큐리티 없이 SSE 발행·STOMP 템플릿만 주입합니다.
     */
    @Configuration
    @Import(RealtimeConfig.class)
    @EnableConfigurationProperties(RealtimeProperties.class)
    static class MinimalRealtimeHarnessConfig {

        @Bean
        AuctionSseEmitterRegistry auctionSseEmitterRegistry() {
            return new AuctionSseEmitterRegistry();
        }

        @Bean
        AuctionSsePublisher auctionSsePublisher(AuctionSseEmitterRegistry registry) {
            return new AuctionSsePublisher(registry);
        }

        @Bean
        SimpMessagingTemplate simpMessagingTemplate() {
            return new SimpMessagingTemplate(
                    new ExecutorSubscribableChannel(Executors.newSingleThreadExecutor())
            );
        }
    }

    @Test
    @DisplayName("realtime.type=sse → AuctionRealtimeBroadcaster는 SSE 구현체")
    void whenSse_thenBroadcasterIsSseImplementation() {
        runner.withPropertyValues("realtime.type=sse")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(AuctionRealtimeBroadcaster.class);
                    assertThat(ctx.getBean(AuctionRealtimeBroadcaster.class))
                            .isInstanceOf(SseAuctionRealtimeBroadcaster.class);
                    assertThat(ctx).hasSingleBean(BidPushPublisher.class);
                });
    }

    @Test
    @DisplayName("realtime.type=websocket → AuctionRealtimeBroadcaster는 STOMP 구현체")
    void whenWebsocket_thenBroadcasterIsStompImplementation() {
        runner.withPropertyValues("realtime.type=websocket")
                .run(ctx -> assertThat(ctx.getBean(AuctionRealtimeBroadcaster.class))
                        .isInstanceOf(WsAuctionRealtimeBroadcaster.class));
    }

    @Test
    @DisplayName("레거시 별칭 WS → 웹소켓 구현체 선택")
    void whenWsAlias_thenWebsocketImplementation() {
        runner.withPropertyValues("realtime.type=WS")
                .run(ctx -> assertThat(ctx.getBean(AuctionRealtimeBroadcaster.class))
                        .isInstanceOf(WsAuctionRealtimeBroadcaster.class));
    }
}
