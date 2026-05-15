export type AuctionRealtimeEventType = "BID_PLACED" | "PRICE_UPDATED" | "AUCTION_CLOSED";

export interface AuctionRealtimeEnvelope {
    type: AuctionRealtimeEventType;
    data: unknown;
}
