package com.team8.backend.domain.order.dto.payment

// 결제 대행사(PG사) 종류 정의
enum class PaymentProvider {
    PORTONE_V2,

    // 향후 확장성(다중 PG사)을 위한 예약
    // TOSS_PAYMENTS,
    // KAKAO_PAY
}
