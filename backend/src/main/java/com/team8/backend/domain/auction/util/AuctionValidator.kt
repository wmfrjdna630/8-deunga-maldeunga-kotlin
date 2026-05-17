package com.team8.backend.domain.auction.util

object AuctionValidator {
    @JvmStatic
    fun isBidUnitMultipleOf100(bidUnit: Int?): Boolean =
        bidUnit == null || bidUnit % 100 == 0
}