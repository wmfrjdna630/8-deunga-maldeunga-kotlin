package com.team8.backend.domain.bid.dto

@JvmRecord
data class BidRequest(
    @JvmField val auctionId: Long,
    @JvmField val bidPrice: Long
) 