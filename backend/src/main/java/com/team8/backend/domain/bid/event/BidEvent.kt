package com.team8.backend.domain.bid.event

data class BidEvent(
    val auctionId: Long,
    val bidPrice: Long,
    val bidderId: Long?,
    val bidedAt: String,
    val nickname: String,
)
