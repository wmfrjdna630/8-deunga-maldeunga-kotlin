package com.team8.backend.domain.order.service.payment

import com.team8.backend.domain.order.dto.payment.CommonPaymentInfo
import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// 포트원(PortOne V2) 전용 결제 내역 조회 및 변환 전략 구현체
@Component
class PortOnePaymentStrategy(
    private val portOneService: PortOneService,
) : PaymentClientStrategy {
    // 포트원 결제 요청 여부 확인
    override fun supports(provider: PaymentProvider): Boolean = provider == PaymentProvider.PORTONE_V2

    // 포트원 결제 내역 조회 및 내부 공통 규격(CommonPaymentInfo) 매핑
    override fun getPaymentInfo(paymentId: String): CommonPaymentInfo {
        // 포트원 외부 API 통신 및 결제 데이터 획득
        val accessToken = portOneService.accessToken
        val paymentData =
            portOneService.getPaymentInfo(paymentId, accessToken)
                ?: throw CustomException(ErrorCode.PORTONE_ERROR)

        // 포트원 응답 구조에서 실제 결제 주체(is_primary) 데이터 추출
        val transactions = paymentData["transactions"] as? List<*>
        val primaryTx =
            transactions
                ?.filterIsInstance<Map<String, Any?>>()
                ?.find { it["is_primary"] == true }
                ?: throw CustomException(ErrorCode.PORTONE_ERROR)

        // 결제 상태 및 최종 결제 금액 데이터 추출
        val status = primaryTx["status"] as? String
        val amountMap = primaryTx["amount"] as? Map<String, Any?>
        val paidAmount = (amountMap?.get("total") as? Number)?.toLong() ?: 0L

        // 공통 결제 규격으로 변환하여 반환
        return CommonPaymentInfo(
            paymentId = paymentId,
            provider = PaymentProvider.PORTONE_V2,
            isPaid = (status == "PAID"),
            paidAmount = paidAmount,
        )
    }
}
