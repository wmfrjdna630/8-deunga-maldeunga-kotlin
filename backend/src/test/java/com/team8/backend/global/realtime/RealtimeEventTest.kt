package com.team8.backend.global.realtime

import com.team8.backend.domain.auction.entity.QAuction.auction
import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.auctionClosed
import com.team8.backend.global.realtime.event.RealtimeEvent.Companion.bidPlaced
import com.team8.backend.global.realtime.event.RealtimeEventType
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/**
 * AuctionRealtimeEvent 생성 테스트
 */
@DisplayName("AuctionRealtimeEvent 테스트")
internal class RealtimeEventTest {
    private val bid =
        BidEvent(
            auctionId = 99L,
            bidPrice = 5000L,
            bidderId = 7L,
            bidedAt = "2026-01-01T00:00:00",
            nickname = "nick",
        )

    @Test
    @DisplayName("입찰 이벤트 생성")
    fun createBidPlacedEvent() {
        val event = bidPlaced(bid)

        assertThat(event.type).isEqualTo(RealtimeEventType.BID_PLACED.name)
        assertThat(event.data).isSameAs(bid)
    }

    @Test
    @DisplayName("경매 종료 이벤트 생성")
    fun createAuctionClosedEvent() {
        val auction =
            AuctionEvent(
                auctionId = 42L,
            )
        val event = auctionClosed(auction)

        assertThat(event.type).isEqualTo(RealtimeEventType.AUCTION_CLOSED.name)
        assertThat(event.data).isEqualTo(mapOf("auctionId" to auction.auctionId))

        @Suppress("UNCHECKED_CAST")
        val map = event.data as Map<String, Any>

        assertThat(map).containsEntry("auctionId", 42L)
    }
}
