package com.team8.backend.domain.order.dto.request

import jakarta.validation.constraints.NotBlank

@JvmRecord
data class OrderAddressRequest(
    @field:NotBlank(message = "배송지는 필수 입력 항목입니다.")
    val shippingAddress: String,
    val saveAsDefault: Boolean = false
)
