package com.team8.backend.domain.auction.dto.response

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import java.time.LocalDateTime

/**
 * 8팀 경매 상품 응답 DTO
 * Kotlin 2.3.0 및 JDK 25 최적화 버전
 */
@JvmRecord
data class AuctionResponse(
    @JvmField val auctionId: Long? = null,
    @JvmField val sellerId: Long? = null,
    @JvmField val title: String? = null,
    @JvmField val imageUrl: String? = null,
    @JvmField val description: String? = null,
    @JvmField val startPrice: Long? = null,
    @JvmField val currentPrice: Long? = null,
    @JvmField val lastBidderId: Long? = null,
    @JvmField val bidUnit: Int? = null,
    @JvmField val status: AuctionStatus? = null,
    @JvmField val startedAt: LocalDateTime? = null,
    @JvmField val endedAt: LocalDateTime? = null,
    @JvmField val version: Long? = null,
    @JvmField val deletedAt: LocalDateTime? = null
) {
    companion object {
        @JvmStatic
        fun from(auction: Auction): AuctionResponse {
            return with(auction) {
                AuctionResponse(
                    auctionId = auctionId,
                    sellerId = seller?.userId,
                    title = title,
                    imageUrl = imageUrl,
                    description = description,
                    startPrice = startPrice,
                    currentPrice = currentPrice,
                    lastBidderId = lastBidder?.userId,
                    bidUnit = bidUnit,
                    status = status,
                    startedAt = startedAt,
                    endedAt = endedAt,
                    version = version,
                    deletedAt = deletedAt
                )
            }
        }
    }
}