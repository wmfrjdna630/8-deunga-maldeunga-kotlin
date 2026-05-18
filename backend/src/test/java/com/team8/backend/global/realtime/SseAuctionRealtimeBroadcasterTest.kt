package com.team8.backend.global.realtime

import com.team8.backend.global.realtime.AuctionRealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.sse.AuctionSsePublisher
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.verify
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.eq

/**
 * SSE 구현체는 [AuctionSsePublisher]에만 위임합니다.
 * 코틀린으로 옮길 때도 "한 줄 위임" 구조가 유지되는지 단위 테스트로 고정합니다.
 */
@ExtendWith(MockitoExtension::class)
@DisplayName("SseAuctionRealtimeBroadcaster")
internal class SseAuctionRealtimeBroadcasterTest {

    @Mock
    lateinit var ssePublisher: AuctionSsePublisher

    @InjectMocks
    lateinit var broadcaster: SseAuctionRealtimeBroadcaster

    @Test
    @DisplayName("broadcast는 동일 auctionId·이벤트로 SsePublisher.publish 호출")
    fun delegatesToSsePublisher() {
        val evt = auctionClosed(8L)

        broadcaster.broadcast(8L, evt)

        verify(ssePublisher).publish(eq(8L), eq(evt))
    }
}