package com.team8.backend.domain.order.dto.payment

// 외부 PG사 결제 응답을 시스템 내부에서 사용하기 위한 공통 규격 어댑터
data class CommonPaymentInfo(
    val paymentId: String, // 외부 결제 고유 번호
    val provider: PaymentProvider, // 결제 대행사 식별자
    val isPaid: Boolean, // 실제 결제 완료 여부
    @Suppress("ktlint:standard:value-parameter-comment")
    val paidAmount: Long, // 외부 PG사에 기록된 실제 결제 금액
)
