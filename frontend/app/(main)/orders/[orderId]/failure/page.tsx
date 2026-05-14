"use client";

import { use } from "react";
import { LoadingSpinner } from "@/components/common/LoadingSpinner";
import { ErrorMessage } from "@/components/common/ErrorMessage";
import { useOrder } from "@/lib/hooks/useOrder";
import { PaymentFailureCard } from "@/components/order/PaymentFailureCard";

interface OrderFailurePageProps {
  params: Promise<{ orderId: string }>;
}


export default function OrderFailurePage({ params }: OrderFailurePageProps) {
  const { orderId } = use(params);
  const id = Number(orderId);

  const { data: order, isLoading, isError } = useOrder(id);

  if (isLoading) {
    return (
      <div className="flex justify-center py-16">
        <LoadingSpinner />
      </div>
    );
  }

  if (isError || !order) {
    return <ErrorMessage message="주문 정보를 불러오는 데 실패했습니다." />;
  }

  return (
    <div className="max-w-lg mx-auto py-8 px-4">
      <PaymentFailureCard orderId={order.orderId} />
    </div>
  );
}