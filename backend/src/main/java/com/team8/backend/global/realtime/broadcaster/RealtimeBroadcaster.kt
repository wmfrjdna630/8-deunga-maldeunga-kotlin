package com.team8.backend.global.realtime.broadcaster

import com.team8.backend.global.realtime.event.RealtimeEvent

interface RealtimeBroadcaster {
    // 실시간 입찰내용 브로드캐스팅 인터페이스
    fun broadcast(
        auctionId: Long,
        event: RealtimeEvent,
    )
}
