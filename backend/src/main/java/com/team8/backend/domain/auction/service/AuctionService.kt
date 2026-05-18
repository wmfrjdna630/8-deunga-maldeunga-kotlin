package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.AuctionStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface AuctionService {
    fun getAuctions(
        pageable: Pageable,
        keyword: String?,
        minPrice: Long?,
        maxPrice: Long?,
        statuses: List<AuctionStatus>?,
    ): Page<AuctionResponse>

    fun getAuction(auctionId: Long): AuctionResponse

    fun getMyAuctions(
        userId: Long,
        page: Int,
        size: Int,
    ): Page<AuctionResponse>

    fun getMyAuction(
        userId: Long,
        auctionId: Long,
    ): AuctionResponse
}
