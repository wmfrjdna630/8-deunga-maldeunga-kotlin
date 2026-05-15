package com.team8.backend.global.sse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AuctionSseEmitterRegistry")
class AuctionSseEmitterRegistryTest {

    private final AuctionSseEmitterRegistry registry =
            new AuctionSseEmitterRegistry();

    @Test
    @DisplayName("auctionId 별로 emitter 저장 가능")
    void saveEmitter() {

        SseEmitter emitter = new SseEmitter();

        registry.save(1L, emitter);

        Set<SseEmitter> result = registry.get(1L);

        assertThat(result)
                .hasSize(1)
                .contains(emitter);
    }

    @Test
    @DisplayName("같은 auctionId 에 여러 emitter 저장 가능")
    void saveMultipleEmitters() {

        SseEmitter emitter1 = new SseEmitter();
        SseEmitter emitter2 = new SseEmitter();

        registry.save(1L, emitter1);
        registry.save(1L, emitter2);

        Set<SseEmitter> result = registry.get(1L);

        assertThat(result)
                .hasSize(2)
                .contains(emitter1, emitter2);
    }

    @Test
    @DisplayName("emitter 제거 가능")
    void removeEmitter() {

        SseEmitter emitter = new SseEmitter();

        registry.save(1L, emitter);
        registry.remove(1L, emitter);

        assertThat(registry.get(1L)).isEmpty();
    }

    @Test
    @DisplayName("마지막 emitter 제거 시 auctionId 도 제거")
    void removeLastEmitter() {

        SseEmitter emitter = new SseEmitter();

        registry.save(1L, emitter);
        registry.remove(1L, emitter);

        assertThat(registry.get(1L)).isEmpty();
    }
}