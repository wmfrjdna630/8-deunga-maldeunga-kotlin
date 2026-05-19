import { useQuery, keepPreviousData } from "@tanstack/react-query";
import { getAuctions, getMyAuction, getMyAuctions } from "@/lib/api/auction";
import { MOCK_AUCTIONS, MOCK_AUCTIONS_PAGE } from "@/lib/mocks/data";
import type { PageResponse } from "@/types/api";

const USE_MOCK = process.env.NEXT_PUBLIC_USE_MOCK === "true";

function toPageResponse<T>(content: T[], page: number, size: number): PageResponse<T> {
  const totalElements = content.length;
  const totalPages = totalElements === 0 ? 0 : Math.ceil(totalElements / size);
  const pagedContent = content.slice(page * size, page * size + size);

  return {
    content: pagedContent,
    page,
    size,
    numberOfElements: pagedContent.length,
    totalElements,
    totalPages,
    first: page === 0,
    last: totalPages === 0 || page >= totalPages - 1,
    hasNext: page < totalPages - 1,
    hasPrevious: page > 0,
  };
}

export function useAuctions(
  page = 0,
  size = 10,
  keyword?: string,
  sort = "startedAt,desc",
  minPrice?: number,
  maxPrice?: number,
  statuses?: string[],
) {
  return useQuery({
    queryKey: ["auctions", page, size, keyword, sort, minPrice, maxPrice, statuses],
    queryFn: USE_MOCK
      ? () => Promise.resolve(MOCK_AUCTIONS_PAGE)
      : () => getAuctions(page, size, keyword, sort, minPrice, maxPrice, statuses),
    placeholderData: keepPreviousData,
  });
}

export function useMyAuctions(enabled = true, page = 0, size = 10) {
  return useQuery({
    queryKey: ["myAuctions", page, size],
    queryFn: USE_MOCK
      ? () => Promise.resolve(toPageResponse(MOCK_AUCTIONS, page, size))
      : () => getMyAuctions(page, size),
    enabled,
  });
}

export function useMyAuction(auctionId: number, enabled = true) {
  return useQuery({
    queryKey: ["myAuction", auctionId],
    queryFn: USE_MOCK
      ? () =>
          Promise.resolve(
            MOCK_AUCTIONS.find((a) => a.auctionId === auctionId) ??
              MOCK_AUCTIONS[0],
          )
      : () => getMyAuction(auctionId),
    enabled: enabled && !!auctionId,
  });
}
