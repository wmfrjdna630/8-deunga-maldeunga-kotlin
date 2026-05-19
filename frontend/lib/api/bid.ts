import { apiFetch } from "./client";
import type { ApiResponse, PageResponse } from "@/types/api";
import type { BidResponse, MyBidResponse, PlaceBidRequest } from "@/types/bid";

export async function placeBid(data: PlaceBidRequest): Promise<BidResponse> {
  const res = await apiFetch.post<ApiResponse<BidResponse>>(
    "/api/auctions/bids/atomic",
    data,
  );
  return res.result;
}

export async function getMyBids(
  page = 0,
  size = 10,
): Promise<PageResponse<MyBidResponse>> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });
  const res = await apiFetch.get<ApiResponse<PageResponse<MyBidResponse>>>(
    `/api/bids/me?${params.toString()}`,
  );
  return res.result;
}

export async function getMyBidHistory(auctionId: number): Promise<MyBidResponse[]> {
  const res = await apiFetch.get<ApiResponse<MyBidResponse[]>>(
    `/api/bids/me/${auctionId}`,
  );
  return res.result;
}

export async function getAuctionBids(auctionId:number) {
  const baseUrl = process.env.NEXT_PUBLIC_API_URL || "";

  const res = await fetch(`${baseUrl}/api/auctions/${auctionId}/bids`);
  return res.json();
}
