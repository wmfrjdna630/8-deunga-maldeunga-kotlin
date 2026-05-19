import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  getOrder,
  getMyOrders,
  payOrder,
  updateShipping,
  registerTracking,
  type OrderHistoryFilter,
  type OrderHistoryRole,
} from "@/lib/api/order";
import { MOCK_ORDERS } from "@/lib/mocks/data";
import type { PageResponse } from "@/types/api";
import { toast } from "sonner";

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

export function useOrder(orderId: number) {
  return useQuery({
    queryKey: ["order", orderId],
    queryFn: USE_MOCK ? () => Promise.resolve(MOCK_ORDERS.find((o) => o.orderId === orderId) ?? MOCK_ORDERS[0]) : () => getOrder(orderId),
    enabled: !!orderId,
  });
}

export function useMyOrders(
  role: OrderHistoryRole,
  filter: OrderHistoryFilter,
  enabled = true,
  page = 0,
  size = 10,
) {
  return useQuery({
    queryKey: ["myOrders", role, filter, page, size],
    queryFn: USE_MOCK
      ? () => Promise.resolve(toPageResponse(MOCK_ORDERS, page, size))
      : () => getMyOrders(role, filter, page, size),
    enabled,
  });
}

// 결제 실행 훅: 파라미터를 객체로 전달받음
export function usePayOrder() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ orderId, paymentId }: { orderId: number; paymentId: string }) => payOrder(orderId, paymentId),
    onSuccess: (_, variables) => {
      // 변수(variables)에서 실제 orderId를 꺼내 쿼리 무효화
      queryClient.invalidateQueries({ queryKey: ["order", variables.orderId] });
      toast.success("결제 처리가 완료되었습니다.");
    },
    onError: (err: any) => {
      toast.error(err.message || "결제 검증에 실패했습니다.");
    }
  });
}

export function useUpdateShipping(orderId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ address, saveAsDefault }: { address: string; saveAsDefault: boolean }) => updateShipping(orderId, address, saveAsDefault),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["order", orderId] });
      queryClient.invalidateQueries({ queryKey: ["me"] });
    },
  });
}

export function useRegisterTracking(orderId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: USE_MOCK ? (_: string) => Promise.resolve() : (trackingNumber: string) => registerTracking(orderId, trackingNumber),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ["order", orderId] });
    },
  });
}
