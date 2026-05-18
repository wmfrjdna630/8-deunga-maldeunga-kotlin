package com.team8.backend.domain.order.service.payment

import com.team8.backend.domain.order.dto.payment.CommonPaymentInfo
import com.team8.backend.domain.order.dto.payment.PaymentProvider

// 다중 결제 대행사(PG사) 연동을 위한 공통 전략 인터페이스
interface PaymentClientStrategy {

    // 해당 전략 구현체가 요청된 PG사를 지원하는지 검증
    fun supports(provider: PaymentProvider): Boolean

    // 외부 PG사 API를 호출하여 결제 내역 조회 및 공통 규격 변환
    fun getPaymentInfo(paymentId: String): CommonPaymentInfo
}
