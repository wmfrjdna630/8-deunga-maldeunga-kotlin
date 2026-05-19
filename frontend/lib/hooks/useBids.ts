import { useQuery } from "@tanstack/react-query";
import { getMyBids } from "@/lib/api/bid";
import { MOCK_MY_BIDS } from "@/lib/mocks/data";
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

export function useMyBids(enabled = true, page = 0, size = 10) {
  return useQuery({
    queryKey: ["myBids", page, size],
    queryFn: USE_MOCK
      ? () => Promise.resolve(toPageResponse(MOCK_MY_BIDS, page, size))
      : () => getMyBids(page, size),
    enabled,
  });
}
