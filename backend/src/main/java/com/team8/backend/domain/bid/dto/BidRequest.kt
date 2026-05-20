package com.team8.backend.domain.bid.dto

import jakarta.validation.constraints.NotNull

// 검증 어노테이션 추가 필요
data class BidRequest(
    @field:NotNull(message = "경매 ID는 필수입니다.")
    val auctionId: Long,
    @field:NotNull(message = "입찰 금액은 필수입니다.")
    val bidPrice: Long,
)
