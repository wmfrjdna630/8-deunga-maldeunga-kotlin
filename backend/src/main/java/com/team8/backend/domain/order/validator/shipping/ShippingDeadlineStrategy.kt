package com.team8.backend.domain.order.validator.shipping

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.springframework.stereotype.Component

// 3. 발송 기한 (72시간) 내에 등록해야 함
@Component
@org.springframework.core.annotation.Order(3)
class ShippingDeadlineStrategy : ShippingValidationStrategy {
    override fun validate(order: Order) {
        if (LocalDateTime.now().isAfter(order.deliveryDeadline)) {
            throw CustomException(ErrorCode.DELIVERY_EXPIRED) // 400-18
        }
    }
}
