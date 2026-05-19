package com.team8.backend.domain.order.validator.payment

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.springframework.stereotype.Component

// 3. 결제 기한 (48시간)이 지나지 않았어야 함
@Component
@org.springframework.core.annotation.Order(3)
class PaymentDeadlineStrategy : PaymentValidationStrategy {
    override fun validate(order: Order) {
        if (LocalDateTime.now().isAfter(order.paymentDeadline)) {
            throw CustomException(ErrorCode.PAYMENT_EXPIRED) // 400-7
        }
    }
}
