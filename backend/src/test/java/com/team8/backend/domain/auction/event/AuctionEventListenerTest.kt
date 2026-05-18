package com.team8.backend.domain.auction.event

import com.team8.backend.global.realtime.broadcaster.RealtimeBroadcaster
import com.team8.backend.global.realtime.event.RealtimeEvent
import com.team8.backend.global.realtime.event.RealtimeEventType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(MockitoExtension::class)
@DisplayName("AuctionEventListener (경매 종료 → AUCTION_CLOSED)")
internal class AuctionEventListenerTest {
    @Mock
    private lateinit var broadcaster: RealtimeBroadcaster

    @InjectMocks
    private lateinit var listener: AuctionEventListener

    @Test
    @DisplayName("도메인 경매 이벤트 수신 시 해당 경매 ID로 AUCTION_CLOSED 브로드캐스트")
    fun handleAuctionEvent_broadcastsAuctionClosed() {
        // Given
        val domainEvent = AuctionEvent(77L)

        // When
        listener.handleAuctionEvent(domainEvent)

        // Then
        val captor = argumentCaptor<RealtimeEvent>()
        verify(broadcaster).broadcast(eq(77L), captor.capture())

        assertThat(captor.firstValue.type).isEqualTo(RealtimeEventType.AUCTION_CLOSED.name)
        assertThat(captor.firstValue.data).isInstanceOf(Map::class.java)

        val body = captor.firstValue.data as Map<String, Any>
        assertThat(body).containsEntry("auctionId", 77L)
    }

    @Test
    @DisplayName("브로드캐스트 실패 시에도 스프링 이벤트 리스너가 예외를 밖으로 던지지 않음")
    fun handleAuctionEvent_doesNotPropagateBroadcasterFailure() {
        // Given
        doThrow(RuntimeException("downstream failure"))
            .whenever(broadcaster)
            .broadcast(any(), any())

        // When & Then
        assertDoesNotThrow {
            listener.handleAuctionEvent(AuctionEvent(1L))
        }
    }
}
