"use client";

import { Client } from "@stomp/stompjs";

import {
    dispatchAuctionRealtimePayload,
    getAuctionRealtimeApiBaseUrl,
    getConfiguredAuctionRealtimeTransport,
} from "./transport";
import type { AuctionRealtimeEnvelope } from "./types";

export interface AuctionRealtimeSubscriptionHandlers {
    onBidPlaced?: (data: unknown) => void;
    onPriceUpdated?: (data: { auctionId: number; currentPrice: number }) => void;
    onAuctionClosed?: (data: unknown) => void;
}

/**
 * 경매 단위 실시간 구독. 앱 코드는 전송 방식을 몰라도 됩니다.
 * @returns 연결 해제 함수
 */
export function subscribeAuctionRealtime(options: {
    auctionId: number;
    handlers: AuctionRealtimeSubscriptionHandlers;
}): () => void {
    const mode = getConfiguredAuctionRealtimeTransport();
    if (mode === "websocket") {
        return subscribeStomp(options);
    }
    return subscribeSse(options);
}

function subscribeSse(options: {
    auctionId: number;
    handlers: AuctionRealtimeSubscriptionHandlers;
}): () => void {
    const { auctionId, handlers } = options;
    const url = `${getAuctionRealtimeApiBaseUrl()}/api/sse/auction/${auctionId}`;
    const es = new EventSource(url);

    const onAuction = (e: MessageEvent) => {
        try {
            const envelope = JSON.parse(String(e.data)) as AuctionRealtimeEnvelope;
            dispatchAuctionRealtimePayload(envelope, handlers);
        } catch (err) {
            console.error("[auction-realtime][sse] parse error", err);
        }
    };

    es.addEventListener("auction", onAuction as EventListener);

    return () => {
        es.removeEventListener("auction", onAuction as EventListener);
        es.close();
    };
}

function subscribeStomp(options: {
    auctionId: number;
    handlers: AuctionRealtimeSubscriptionHandlers;
}): () => void {
    const { auctionId, handlers } = options;
    const wsBaseUrl = process.env.NEXT_PUBLIC_WS_URL || "";

    const client = new Client({
        brokerURL: wsBaseUrl,
        reconnectDelay: 5000,
        debug: (str) => {
            if (process.env.NODE_ENV === "development") {
                console.log("[auction-realtime][stomp]", str);
            }
        },
    });

    client.onConnect = () => {
        client.subscribe(`/topic/auction/${auctionId}`, (message) => {
            try {
                const envelope = JSON.parse(message.body) as AuctionRealtimeEnvelope;
                dispatchAuctionRealtimePayload(envelope, handlers);
                if (envelope.type === "AUCTION_CLOSED") {
                    client.deactivate();
                }
            } catch (err) {
                console.error("[auction-realtime][stomp] parse error", err);
            }
        });
    };

    client.onStompError = (frame) => {
        console.error("[auction-realtime][stomp] error:", frame.headers["message"], frame.body);
    };

    client.activate();

    return () => {
        client.deactivate();
    };
}
