package com.team8.backend.global.realtime;

import com.team8.backend.domain.bid.event.BidEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AuctionRealtimeEvent 생성 테스트
 */
@DisplayName("AuctionRealtimeEvent 테스트")
class AuctionRealtimeEventTest {

    //입찰이벤트 더미데이터
    BidEvent bid = new BidEvent(
            99L, 5000L, 7L, "2026-01-01T00:00:00", "nick"
    );

    @Test
    @DisplayName("입찰 이벤트 생성")
    void createBidPlacedEvent() {

        AuctionRealtimeEvent event = AuctionRealtimeEvent.bidPlaced(bid);

        assertThat(event.type()).isEqualTo(RealtimeAuctionEventType.BID_PLACED.name());

        assertThat(event.data()).isSameAs(bid);
    }

    @Test
    @DisplayName("경매 종료 이벤트 생성")
    void createAuctionClosedEvent() {

        AuctionRealtimeEvent event = AuctionRealtimeEvent.auctionClosed(42L);

        assertThat(event.type()).isEqualTo(RealtimeAuctionEventType.AUCTION_CLOSED.name());

        assertThat(event.data()).isInstanceOf(Map.class);

        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) event.data();

        assertThat(map).containsEntry("auctionId", 42L);
    }
}