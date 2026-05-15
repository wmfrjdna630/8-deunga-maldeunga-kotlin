package com.team8.backend.domain.order.dto.request

import jakarta.validation.constraints.NotBlank

@JvmRecord
data class OrderTrackingRequest(
    @field:NotBlank(message = "송장 번호는 필수입니다.")
    val trackingNumber: String
)
