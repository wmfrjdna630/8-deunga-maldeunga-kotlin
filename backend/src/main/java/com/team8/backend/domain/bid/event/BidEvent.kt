package com.team8.backend.domain.bid.event

data class BidEvent(
    @JvmField val auctionId: Long,
    @JvmField val bidPrice: Long,
    @JvmField val bidderId: Long,
    @JvmField val bidedAt: String,
    @JvmField val nickname: String,
)
