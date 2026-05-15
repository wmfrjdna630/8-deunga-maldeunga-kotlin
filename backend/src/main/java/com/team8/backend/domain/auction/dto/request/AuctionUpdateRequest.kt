package com.team8.backend.domain.auction.dto.request

import com.team8.backend.domain.auction.util.AuctionValidator
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.PositiveOrZero

@JvmRecord
data class AuctionUpdateRequest(
    @JvmField val title: String? = null,
    @JvmField val description: String? = null,
    @JvmField val imageUrl: String? = null,

    @field:PositiveOrZero(message = "시작가는 0원 이상이어야 합니다.")
    @JvmField val startPrice: Long? = null,

    @field:Min(value = 100, message = "입찰 단위는 최소 100원 이상이어야 합니다.")
    @JvmField val bidUnit: Int? = null,

    @field:Min(value = 1, message = "경매 기간은 최소 1일 이상이어야 합니다.")
    @JvmField val durationInDays: Long? = null
) {
    fun withImageUrl(newImageUrl: String?): AuctionUpdateRequest {
        return this.copy(imageUrl = newImageUrl)
    }

    @get:AssertTrue(message = "입찰 단위는 100원 단위로만 설정 가능합니다.")
    val isValidBidUnit: Boolean
        get() = bidUnit?.let { AuctionValidator.isBidUnitMultipleOf100(it) } ?: true
}