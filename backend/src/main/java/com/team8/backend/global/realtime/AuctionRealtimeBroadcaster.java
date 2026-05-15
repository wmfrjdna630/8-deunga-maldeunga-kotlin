package com.team8.backend.global.realtime;

public interface AuctionRealtimeBroadcaster {
    // 실시간 입찰내용 브로드캐스팅 인터페이스
    void broadcast(Long auctionId, AuctionRealtimeEvent event);
}
