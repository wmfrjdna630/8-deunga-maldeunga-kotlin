"use client";

import { useEffect, useLayoutEffect, useRef } from "react";

import { subscribeAuctionRealtime } from "@/lib/realtime/subscribeAuctionRealtime";

export interface UseAuctionRealtimeOptions {
    auctionId: number;
    enabled?: boolean;
    /** BID_PLACED 페이로드 (기존 STOMP `BID`와 동일 역할) */
    onMessage: (bid: unknown) => void;
    /** AUCTION_CLOSED 수신 시 (기존 `END`와 동일 역할) */
    onEnd?: (data?: unknown) => void;
    /** PRICE_UPDATED 수신 시 선택 처리 */
    onPriceUpdated?: (p: { auctionId: number; currentPrice: number }) => void;
}

/**
 * 경매 상세 등에서 사용하는 실시간 구독 훅.
 * `NEXT_PUBLIC_AUCTION_REALTIME_TRANSPORT`가 `sse` 또는 `websocket`일 때 자동으로 전송 계층을 선택합니다.
 */
export function useAuctionRealtime({
    auctionId,
    enabled = true,
    onMessage,
    onEnd,
    onPriceUpdated,
}: UseAuctionRealtimeOptions) {
    const onMessageRef = useRef(onMessage);
    const onEndRef = useRef(onEnd);
    const onPriceUpdatedRef = useRef(onPriceUpdated);

    useLayoutEffect(() => {
        onMessageRef.current = onMessage;
        onEndRef.current = onEnd;
        onPriceUpdatedRef.current = onPriceUpdated;
    });

    useEffect(() => {
        if (!enabled) return;

        const unsubscribe = subscribeAuctionRealtime({
            auctionId,
            handlers: {
                onBidPlaced: (data) => onMessageRef.current(data),
                onPriceUpdated: (p) => onPriceUpdatedRef.current?.(p),
                onAuctionClosed: (data) => onEndRef.current?.(data),
            },
        });

        return () => unsubscribe();
    }, [auctionId, enabled]);
}
