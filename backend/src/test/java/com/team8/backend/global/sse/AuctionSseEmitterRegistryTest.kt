package com.team8.backend.global.sse

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@DisplayName("AuctionSseEmitterRegistry")
internal class AuctionSseEmitterRegistryTest {
    private val registry = AuctionSseEmitterRegistry()

    @Test
    @DisplayName("auctionId 별로 emitter 저장 가능")
    fun saveEmitter() {
        val emitter = SseEmitter()

        registry.save(1L, emitter)

        assertThat(registry.get(1L))
            .hasSize(1)
            .contains(emitter)
    }

    @Test
    @DisplayName("같은 auctionId 에 여러 emitter 저장 가능")
    fun saveMultipleEmitters() {
        val emitter1 = SseEmitter()
        val emitter2 = SseEmitter()

        registry.save(1L, emitter1)
        registry.save(1L, emitter2)

        assertThat(registry.get(1L))
            .hasSize(2)
            .contains(emitter1, emitter2)
    }

    @Test
    @DisplayName("emitter 제거 가능")
    fun removeEmitter() {
        val emitter = SseEmitter()

        registry.save(1L, emitter)
        registry.remove(1L, emitter)

        assertThat(registry.get(1L)).isEmpty()
    }

    @Test
    @DisplayName("마지막 emitter 제거 시 auctionId 도 제거")
    fun removeLastEmitter() {
        val emitter = SseEmitter()

        registry.save(1L, emitter)
        registry.remove(1L, emitter)

        assertThat(registry.get(1L)).isEmpty()
    }
}
