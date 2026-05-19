package com.team8.backend.domain.order.validator

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.validator.authority.SellerAuthorityValidator
import com.team8.backend.domain.order.validator.shipping.ShippingValidationStrategy
import java.util.function.Consumer
import org.springframework.stereotype.Component

//  [판매자] 권한 체크 및 송장 등록 가능 여부
@Component
class OrderShippingValidator(
    private val strategies: List<ShippingValidationStrategy>,
    private val sellerAuthorityValidator: SellerAuthorityValidator,
) {
    fun validate(
        order: Order,
        userId: Long,
    ) {
        sellerAuthorityValidator.validate(order, userId)
        strategies.forEach(
            Consumer
                { strategy: ShippingValidationStrategy ->
                    strategy.validate(order)
                },
        ) // 세부 전략 실행
    }
}
