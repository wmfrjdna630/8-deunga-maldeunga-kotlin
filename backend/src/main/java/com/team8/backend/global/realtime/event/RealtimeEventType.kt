package com.team8.backend.global.realtime.event

/**
 * 경매 실시간 채널에서 사용하는 공통 이벤트 타입 (SSE / WebSocket 동일 페이로드).
 */
enum class RealtimeEventType {
    BID_PLACED,
    AUCTION_CLOSED,
}
