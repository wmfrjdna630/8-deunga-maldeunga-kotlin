package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.dto.response.AuctionResponse

interface AuctionFacade {
    fun createAuction(
        userId: Long,
        request: AuctionCreateRequest,
        image: ImageFile,
    ): AuctionResponse

    fun deleteAuction(
        userId: Long,
        auctionId: Long,
    )

    fun updateAuction(
        userId: Long,
        auctionId: Long,
        request: AuctionUpdateRequest?,
        image: ImageFile?,
    )

    fun closeAuction(auctionId: Long)
}
