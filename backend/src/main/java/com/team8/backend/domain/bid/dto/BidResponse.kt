package com.team8.backend.domain.bid.dto

import java.time.LocalDateTime

data class BidResponse(
    val auctionId: Long,
    @JvmField val bidPrice: Long,
    val bidderId: Long,
    val bidedAt: LocalDateTime,
    val nickname: String,
)
