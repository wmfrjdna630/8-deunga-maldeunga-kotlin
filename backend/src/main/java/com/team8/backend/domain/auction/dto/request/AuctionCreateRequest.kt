package com.team8.backend.domain.auction.dto.request

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.util.AuctionValidator
import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import jakarta.validation.constraints.*
import java.time.LocalDateTime

@JvmRecord
data class AuctionCreateRequest(
    @field:NotBlank(message = "경매 제목은 필수입니다.")
    val title: String? = null,

    @field:NotBlank(message = "상품 설명은 필수입니다.")
    val description: String? = null,

    @field:NotNull(message = "시작가는 필수입니다.")
    @field:PositiveOrZero(message = "시작가는 0원 이상이어야 합니다.")
    val startPrice: Long? = null,

    @field:NotNull(message = "입찰 단위는 필수입니다.")
    @field:Min(value = 100, message = "입찰 단위는 최소 100원 이상이어야 합니다.")
    val bidUnit: Int? = null,

    @field:NotNull(message = "경매 시작 시간은 필수입니다.")
    val startedAt: LocalDateTime? = null,

    @field:NotNull(message = "경매 종료 시간은 필수입니다.")
    val endedAt: LocalDateTime? = null
) {
    @get:AssertTrue(message = "입찰 단위는 100원 단위로만 설정 가능합니다.")
    val isValidBidUnit: Boolean
        get() = bidUnit?.let { AuctionValidator.isBidUnitMultipleOf100(it) } ?: true

    @get:AssertTrue(message = "경매 종료 시간은 시작 시간 이후여야 합니다.")
    val isEndTimeAfterStartTime: Boolean
        get() = if (startedAt != null && endedAt != null) endedAt.isAfter(startedAt) else true

    fun toEntity(seller: User?, imageUrl: String?): Auction {
        if (imageUrl.isNullOrBlank()) {
            throw CustomException(ErrorCode.IMAGE_REQUIRED)
        }

        return Auction.builder()
            .seller(seller)
            .title(title)
            .description(description)
            .imageUrl(imageUrl)
            .startPrice(startPrice)
            .currentPrice(startPrice)
            .bidUnit(bidUnit)
            .status(AuctionStatus.ONGOING)
            .startedAt(startedAt)
            .endedAt(endedAt)
            .build()
    }
}