package com.team8.backend.domain.order.validator

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.validator.authority.BuyerAuthorityValidator
import com.team8.backend.domain.order.validator.payment.PaymentValidationStrategy
import java.util.function.Consumer
import org.springframework.stereotype.Component

// [구매자] 권한 체크 및 결제 가능 여부
@Component
class OrderPaymentValidator(
    private val strategies: List<PaymentValidationStrategy>,
    private val buyerAuthorityValidator: BuyerAuthorityValidator,
) {
    fun validate(
        order: Order,
        userId: Long,
    ) {
        buyerAuthorityValidator.validate(order, userId)
        strategies.forEach(
            Consumer
                { strategy: PaymentValidationStrategy ->
                    strategy.validate(order)
                },
        ) // 세부 전략 실행
    }
}
