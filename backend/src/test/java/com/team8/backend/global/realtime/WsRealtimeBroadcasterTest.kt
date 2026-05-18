package com.team8.backend.global.realtime

import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.broadcaster.WsRealtimeBroadcaster
import com.team8.backend.global.realtime.event.RealtimeEvent
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.bidPlaced
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.springframework.messaging.simp.SimpMessagingTemplate

/**
 * WebSocket(STOMP) 브로드캐스트의 핵심 계약을 검증하는 테스트.
 *
 * 프론트엔드는 `/topic/auction/{auctionId}` 채널을 구독하므로,
 * 서버의 publish 경로가 변경되면 실시간 이벤트를 수신하지 못합니다.
 *
 * 따라서 목적지(destination) 규칙이 변경되었을 때
 * 테스트가 즉시 실패하도록 보호 역할을 합니다.
 */
@ExtendWith(MockitoExtension::class)
@DisplayName("WsAuctionRealtimeBroadcaster")
internal class WsRealtimeBroadcasterTest {
    private val bid =
        BidEvent(
            auctionId = 99L,
            bidPrice = 5000L,
            bidderId = 7L,
            bidedAt = "2026-01-01T00:00:00",
            nickname = "nick",
        )

    @Mock
    lateinit var messagingTemplate: SimpMessagingTemplate

    @InjectMocks
    lateinit var broadcaster: WsRealtimeBroadcaster

    @Test
    @DisplayName("convertAndSend 대상은 /topic/auction/{auctionId}")
    fun sendsToTopicPerAuctionId() {
        val evt = bidPlaced(bid)

        broadcaster.broadcast(5L, evt)

        val captor = argumentCaptor<RealtimeEvent>()
        verify(messagingTemplate).convertAndSend(eq("/topic/auction/5"), captor.capture())
        assertThat(captor.firstValue).isSameAs(evt)
    }
}
