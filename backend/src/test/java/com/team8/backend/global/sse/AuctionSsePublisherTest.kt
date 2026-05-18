package com.team8.backend.global.sse

import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.bidPlaced
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

@ExtendWith(MockitoExtension::class)
@DisplayName("AuctionSsePublisher")
internal class AuctionSsePublisherTest {
    @Mock
    lateinit var registry: AuctionSseEmitterRegistry

    @Mock
    lateinit var emitter: SseEmitter

    @InjectMocks
    lateinit var publisher: AuctionSsePublisher

    @Test
    @DisplayName("모든 emitter 에 이벤트 전송")
    fun publishToAllEmitters() {
        val bid =
            BidEvent(
                auctionId = 99L,
                bidPrice = 5000L,
                bidderId = 7L,
                bidedAt = "2026-01-01T00:00:00",
                nickname = "nick",
            )

        whenever(registry.get(1L)).thenReturn(mutableSetOf(emitter))

        publisher.publish(1L, bidPlaced(bid))

        verify(emitter, times(1)).send(any<SseEmitter.SseEventBuilder>())
    }

    @Test
    @DisplayName("send 실패 시 dead emitter 제거")
    fun removeDeadEmitterWhenSendFails() {
        val evt = AuctionEvent(auctionId = 8L)
        whenever(registry.get(8L)).thenReturn(mutableSetOf(emitter))

        doThrow(IllegalStateException("broken pipe"))
            .whenever(emitter)
            .send(any<SseEmitter.SseEventBuilder>())

        publisher.publish(8L, auctionClosed(evt))

        verify(registry).remove(8L, emitter)
    }
}
