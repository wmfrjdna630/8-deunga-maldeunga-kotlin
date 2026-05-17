package com.team8.backend.domain.order.validator.address

import com.team8.backend.domain.order.entity.Order

interface AddressValidationStrategy {
    fun validate(order: Order)
}
