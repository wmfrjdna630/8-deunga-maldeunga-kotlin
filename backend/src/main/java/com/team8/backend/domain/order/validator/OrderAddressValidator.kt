package com.team8.backend.domain.order.validator

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.validator.address.AddressValidationStrategy
import com.team8.backend.domain.order.validator.authority.BuyerAuthorityValidator
import java.util.function.Consumer
import org.springframework.stereotype.Component

// [구매자] 배송지 수정 가능 여부
@Component
class OrderAddressValidator(
    private val strategies: List<AddressValidationStrategy>,
    private val buyerAuthorityValidator: BuyerAuthorityValidator,
) {
    fun validate(
        order: Order,
        userId: Long,
    ) {
        buyerAuthorityValidator.validate(order, userId)
        strategies.forEach(
            Consumer
                { strategy: AddressValidationStrategy ->
                    strategy.validate(order)
                },
        )
    }
}
