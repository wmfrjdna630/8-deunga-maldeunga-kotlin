package com.team8.backend.domain.order.validator.shipping

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// 1. 결제가 완료(PAID) 상태여야 함
@Component
@org.springframework.core.annotation.Order(1)
class ShippingStatusStrategy : ShippingValidationStrategy {
    override fun validate(order: Order) {
        if (order.status != OrderStatus.PAID) {
            throw CustomException(ErrorCode.INVALID_ORDER_STATE) // 400-6
        }
    }
}
