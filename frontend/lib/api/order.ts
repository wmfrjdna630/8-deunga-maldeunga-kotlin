import { apiFetch } from "./client";
import type { ApiResponse } from "@/types/api";
import type { OrderResponse } from "@/types/order";

export type OrderHistoryRole = "BUYER" | "SELLER";
export type OrderHistoryFilter = "ONGOING" | "COMPLETED";

export async function getOrder(orderId: number): Promise<OrderResponse> {
  const res = await apiFetch.get<ApiResponse<OrderResponse>>(`/api/orders/${orderId}`);
  return res.result;
}

export async function getMyOrders(
  role: OrderHistoryRole,
  filter: OrderHistoryFilter,
): Promise<OrderResponse[]> {
  const params = new URLSearchParams({
    role,
    filter,
  });
  const res = await apiFetch.get<ApiResponse<OrderResponse[]>>(
    `/api/orders/me?${params.toString()}`,
  );
  return res.result;
}

// 결제 검증 API 호출 - 백엔드의 POST /{orderId}/pay와 연결
export async function payOrder(orderId: number, paymentId: string): Promise<void> {
  await apiFetch.post(`/api/orders/${orderId}/pay`, { paymentId });
}

export async function updateShipping(
  orderId: number,
  shippingAddress: string,
  saveAsDefault: boolean,
): Promise<void> {
  await apiFetch.post(`/api/orders/${orderId}/shipping`, {
    shippingAddress,
    saveAsDefault
  });
}

export async function registerTracking(
  orderId: number,
  trackingNumber: string,
): Promise<void> {
  await apiFetch.post(`/api/orders/${orderId}/tracking`, { trackingNumber });
}
