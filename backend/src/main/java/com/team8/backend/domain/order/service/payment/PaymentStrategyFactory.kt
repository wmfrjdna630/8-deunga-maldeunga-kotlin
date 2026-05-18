package com.team8.backend.domain.order.service.payment

import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// 요청된 결제 수단에 맞는 전략 객체를 동적으로 제공하는 팩토리
@Component
class PaymentStrategyFactory(
    private val strategies: List<PaymentClientStrategy>
) {
    // 요청된 PG사(provider)를 지원하는 전략 구현체 탐색 및 반환
    fun getStrategy(provider: PaymentProvider): PaymentClientStrategy {
        return strategies.find { it.supports(provider) }
            ?: throw CustomException(ErrorCode.PORTONE_ERROR)
    }
}
