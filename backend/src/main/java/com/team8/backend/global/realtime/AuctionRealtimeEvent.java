package com.team8.backend.global.realtime;

import com.team8.backend.domain.bid.event.BidEvent;

import java.util.Map;

/**
 * SSE·STOMP 모두 동일 JSON 형태로 전달되는 래퍼.
 *
 * @param type {@link RealtimeAuctionEventType} 이름과 동일한 문자열
 * @param data 타입별 페이로드
 */
public record AuctionRealtimeEvent(String type, Object data) {

    // 입찰 발생 시 이벤트 래퍼-
    public static AuctionRealtimeEvent bidPlaced(BidEvent bid) {
        return new AuctionRealtimeEvent(RealtimeAuctionEventType.BID_PLACED.name(), bid);
    }

    //현재는 필요없는 입찰발생 이벤트 간소화 래퍼
    //추후 다른 이벤트 활용예정(푸시알람_)
//    public static AuctionRealtimeEvent priceUpdated(Long auctionId, Long currentPrice) {
//        return new AuctionRealtimeEvent(
//                RealtimeAuctionEventType.PRICE_UPDATED.name(),
//                Map.of("auctionId", auctionId, "currentPrice", currentPrice)
//        );
//    }
    //경매 종료 시 이벤트 래퍼
    public static AuctionRealtimeEvent auctionClosed(Long auctionId) {
        return new AuctionRealtimeEvent(
                RealtimeAuctionEventType.AUCTION_CLOSED.name(),
                Map.of("auctionId", auctionId)
        );
    }
}
