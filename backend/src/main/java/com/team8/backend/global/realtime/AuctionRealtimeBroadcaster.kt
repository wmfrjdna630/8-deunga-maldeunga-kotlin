package com.team8.backend.global.realtime

interface AuctionRealtimeBroadcaster {
    // 실시간 입찰내용 브로드캐스팅 인터페이스
    fun broadcast(auctionId: Long, event: AuctionRealtimeEvent)
}
