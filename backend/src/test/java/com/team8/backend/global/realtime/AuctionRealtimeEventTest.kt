package com.team8.backend.global.realtime

import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.AuctionRealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.realtime.AuctionRealtimeEvent.Companion.bidPlaced
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * AuctionRealtimeEvent 생성 테스트
 */
@DisplayName("AuctionRealtimeEvent 테스트")
internal class AuctionRealtimeEventTest {

    private val bid = BidEvent(
        auctionId = 99L,
        bidPrice = 5000L,
        bidderId = 7L,
        bidedAt = "2026-01-01T00:00:00",
        nickname = "nick"
    )

    @Test
    @DisplayName("입찰 이벤트 생성")
    fun createBidPlacedEvent() {
        val event = bidPlaced(bid)

        assertThat(event.type).isEqualTo(AuctionRealtimeEventType.BID_PLACED.name)
        assertThat(event.data).isSameAs(bid)
    }

    @Test
    @DisplayName("경매 종료 이벤트 생성")
    fun createAuctionClosedEvent() {
        val event = auctionClosed(42L)

        assertThat(event.type).isEqualTo(AuctionRealtimeEventType.AUCTION_CLOSED.name)
        assertThat(event.data).isInstanceOf(MutableMap::class.java)

        @Suppress("UNCHECKED_CAST")
        val map = event.data as Map<String, Any>

        assertThat(map).containsEntry("auctionId", 42L)
    }
}