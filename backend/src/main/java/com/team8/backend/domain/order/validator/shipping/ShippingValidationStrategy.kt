package com.team8.backend.domain.order.validator.shipping

import com.team8.backend.domain.order.entity.Order

interface ShippingValidationStrategy {
    fun validate(order: Order)
}
