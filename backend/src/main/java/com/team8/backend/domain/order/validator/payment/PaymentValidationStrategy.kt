package com.team8.backend.domain.order.validator.payment

import com.team8.backend.domain.order.entity.Order

interface PaymentValidationStrategy {
    fun validate(order: Order)
}
