package com.team8.backend.domain.bid.dto

import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.bid.entity.Bid
import java.time.LocalDateTime

@JvmRecord
data class MyBidResponse(
    val bidId: Long?,
    val auctionId: Long?,
    val auctionTitle: String?,
    val auctionImageUrl: String?,
    val myBidPrice: Long?,
    val currentPrice: Long?,
    val auctionStatus: AuctionStatus?,
    val sellerId: Long?,
    val sellerNickname: String?,
    val bidAt: LocalDateTime?,
    val auctionEndedAt: LocalDateTime?,
    val lastBidderId: Long?,
) {
    companion object {
        @JvmStatic
        fun from(bid: Bid): MyBidResponse {
            val auction = bid.auction
            val seller = auction.seller
            val lastBidder = auction.lastBidder

            return MyBidResponse(
                bid.bidId,
                auction.auctionId,
                auction.title,
                auction.imageUrl,
                bid.bidPrice,
                auction.currentPrice,
                auction.status,
                seller.userId,
                seller.nickname,
                bid.bidedAt,
                auction.endedAt,
                lastBidder?.userId,
            )
        }
    }
}
