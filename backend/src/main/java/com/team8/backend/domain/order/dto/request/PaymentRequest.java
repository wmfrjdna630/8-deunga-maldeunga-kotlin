package com.team8.backend.domain.order.dto.request;

import jakarta.validation.constraints.NotBlank;

public record PaymentRequest(
        @NotBlank(message = "결제 고유 번호(payment_id)는 필수입니다.")
        String paymentId
) {}
