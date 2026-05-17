package com.team8.backend.domain.order.validator.payment

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Component

// 1. 결제가 완료된 상태에서 결제 시 400-8 에러코드
@Component
@org.springframework.core.annotation.Order(1)
class PaymentAlreadyPaidStrategy : PaymentValidationStrategy {
    override fun validate(order: Order) {
        if (order.isAlreadyPaid) {
            throw CustomException(ErrorCode.ALREADY_PAID)
        }
    }
}
