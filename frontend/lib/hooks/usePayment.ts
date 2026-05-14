"use client";

import { usePayOrder } from "./useOrder";
import { toast } from "sonner";

// V2 SDK를 위한 타입 선언
declare global {
  interface Window {
    PortOne: any;
  }
}

export function usePayment() {
  const payOrderMutation = usePayOrder();

  const handlePayment = async (orderData: {
    orderId: number;
    amount: number;
    productName: string;
    buyerEmail: string;
  }) => {
    const { PortOne } = window;
    if (!PortOne) {
      toast.error("결제 모듈을 로드하지 못했습니다.");
      return;
    }

    const storeId = process.env.NEXT_PUBLIC_PORTONE_CODE;

    if (!storeId) {
      console.error("환경 변수 NEXT_PUBLIC_PORTONE_CODE가 누락되었습니다.");
      toast.error("결제 설정 오류가 발생했습니다.");
      return;
    }

    try {
      console.log("[PortOne-V2] 결제 요청 시작:", orderData);
      
      // V2 방식 결제 요청
      const response = await PortOne.requestPayment({
        storeId: storeId,
        channelKey: "channel-key-93510523-8a77-4018-8aff-ad0e8ad5872d", // 카카오페이
        // channelKey: "channel-key-9dc67521-ef3b-464a-a049-abfe7c39b664", // KG 이니시스
        paymentId: `order_${orderData.orderId}_${new Date().getTime()}`,
        orderName: orderData.productName,
        totalAmount: orderData.amount,
        currency: "CURRENCY_KRW",
        payMethod: "EASY_PAY", // 카카오페이
        // payMethod: "CARD", // KG 이니시스 카드 결제
        customer: {
          email: orderData.buyerEmail,
        },
        redirectUrl: `${process.env.NEXT_PUBLIC_API_URL}/api/orders/payment/mobile-result`,
      });

      // 결제창이 닫힌 후 응답 처리 (V2는 응답에 code가 있으면 에러)
      if (response.code != null) {
        console.warn("[PortOne-V2] 결제 실패 또는 취소:", response.message);
        toast.error(`결제 실패: ${response.message}`);
        return;
      }

      // 결제 성공 (V2에서는 response.paymentId가 유효함)
      console.log("[PortOne-V2] 결제 성공! 백엔드 검증 요청 시작 - paymentId:", response.paymentId);
      
      payOrderMutation.mutate({ 
        orderId: orderData.orderId, 
        paymentId: response.paymentId
      }, {
        onSuccess: () => {
          console.log("[PortOne-V2] 백엔드 처리 완료");
          window.location.href = `/orders/${orderData.orderId}/success`;
        },
        onError: (err: any) => {
          console.error("[PortOne-V2] 백엔드 검증 에러:", err);
          toast.error(err.message || "결제 검증에 실패했습니다.");
        }
      });

    } catch (error: any) {
      console.error("[PortOne-V2] 예외 발생:", error);
      toast.error("결제 진행 중 예상치 못한 오류가 발생했습니다.");
    }
  };

  return { handlePayment, isProcessing: payOrderMutation.isPending };
}
