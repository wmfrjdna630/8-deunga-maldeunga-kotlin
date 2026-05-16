package com.team8.backend.global.realtime

import com.team8.backend.domain.bid.event.BidEvent

/**
 * SSE·STOMP 모두 동일 JSON 형태로 전달되는 래퍼.
 * 
 * @param type [AuctionRealtimeEventType] 이름과 동일한 문자열
 * @param data 타입별 페이로드
 */
@JvmRecord
data class AuctionRealtimeEvent(@JvmField val type: String, @JvmField val data: Any) {
    companion object {
        // 입찰 발생 시 이벤트 래퍼
        @JvmStatic
        fun bidPlaced(bid: BidEvent): AuctionRealtimeEvent {
            return AuctionRealtimeEvent(AuctionRealtimeEventType.BID_PLACED.name, bid)
        }

        @JvmStatic
        //경매 마감 시 이벤트 래퍼
        fun auctionClosed(auctionId: Long): AuctionRealtimeEvent {
            return AuctionRealtimeEvent(
                AuctionRealtimeEventType.AUCTION_CLOSED.name,
                mapOf("auctionId" to auctionId)
            )
        }

        //현재는 필요없는 입찰발생 이벤트 간소화 래퍼
        //추후 다른 이벤트 활용예정(푸시알람_)
        //    public static AuctionRealtimeEvent priceUpdated(Long auctionId, Long currentPrice) {
        //        return new AuctionRealt imeEvent(
        //                RealtimeAuctionEventType.PRICE_UPDATED.name(),
        //                Map.of("auctionId", auctionId, "currentPrice", currentPrice)
        //        );
        //    }
        //경매 종료 시 이벤트 래퍼
    }
}
