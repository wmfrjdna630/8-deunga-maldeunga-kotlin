import type { AuctionRealtimeEventType } from "./types";

const API_BASE = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export type AuctionRealtimeWireTransport = "sse" | "websocket";

/**
 * 빌드 시점에 주입되는 `NEXT_PUBLIC_*` 기준으로 현재 사용 중인 전송 방식을 반환합니다.
 * 런타임에서 `window`를 바꿔도 클라이언트 번들 값은 바뀌지 않으므로, 전환 시 재빌드가 필요합니다.
 */
export function getConfiguredAuctionRealtimeTransport(): AuctionRealtimeWireTransport {
    const raw = (process.env.NEXT_PUBLIC_AUCTION_REALTIME_TRANSPORT ?? "sse").trim().toLowerCase();
    if (raw === "websocket" || raw === "ws") {
        return "websocket";
    }
    return "sse";
}

export function getAuctionRealtimeApiBaseUrl(): string {
    return API_BASE;
}

export function dispatchAuctionRealtimePayload(
    envelope: { type: string; data: unknown },
    callbacks: {
        onBidPlaced?: (data: unknown) => void;
        onPriceUpdated?: (data: { auctionId: number; currentPrice: number }) => void;
        onAuctionClosed?: (data: unknown) => void;
    },
): void {
    const t = envelope.type as AuctionRealtimeEventType | string;
    switch (t) {
        case "BID_PLACED":
            callbacks.onBidPlaced?.(envelope.data);
            break;
        case "PRICE_UPDATED":
            callbacks.onPriceUpdated?.(envelope.data as { auctionId: number; currentPrice: number });
            break;
        case "AUCTION_CLOSED":
            callbacks.onAuctionClosed?.(envelope.data);
            break;
        default:
            console.warn("[auction-realtime] unknown event type:", envelope.type);
    }
}
