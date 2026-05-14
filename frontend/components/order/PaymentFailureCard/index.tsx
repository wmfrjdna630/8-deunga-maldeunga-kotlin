import { AlertCircle } from "lucide-react";
import Link from "next/link";

import { buttonVariants } from "@/components/ui/button";
import { cn } from "@/lib/utils";

interface PaymentFailureCardProps {
  orderId: number;
}

export function PaymentFailureCard({ orderId }: PaymentFailureCardProps) {
  return (
    <div className="flex flex-col items-center gap-6 rounded-xl border border-destructive/20 bg-card p-8 text-center">
      <div className="flex flex-col items-center gap-3">
        {/* 실패를 나타내는 빨간색 AlertCircle 아이콘 */}
        <AlertCircle className="h-16 w-16 text-destructive" />
        <h1 className="text-2xl font-bold text-destructive">결제 실패</h1>
        <p className="text-sm text-muted-foreground">
          결제 처리 중 오류가 발생했습니다.
        </p>
      </div>

      <div className="w-full rounded-lg bg-muted/50 p-4 flex flex-col gap-3">
        <div className="flex justify-between items-center text-sm">
          <span className="text-muted-foreground">주문번호</span>
          <span className="font-mono font-medium">#{orderId}</span>
        </div>
        <p className="text-xs text-muted-foreground text-left leading-relaxed">
          결제 도중 창을 닫았거나 결제 수단의 잔액 부족, 혹은 일시적인 네트워크 오류일 수 있습니다.
        </p>
      </div>

      <p className="text-xs text-muted-foreground">
        다시 결제를 시도하시려면 주문 상세 페이지로 이동해 주세요.
      </p>

      <div className="flex flex-col sm:flex-row gap-3 w-full">
        {/* 주문 상세 페이지로 돌아가기 (다시 시도) */}
        <Link
          href={`/orders/${orderId}`}
          className={cn(buttonVariants({ variant: "default" }), "flex-1")}
        >
          주문 상세에서 다시 시도
        </Link>
        {/* 마이페이지로 이동 */}
        <Link
          href="/profile"
          className={cn(buttonVariants({ variant: "outline" }), "flex-1")}
        >
          마이페이지에서 확인
        </Link>
      </div>
    </div>
  );
}
