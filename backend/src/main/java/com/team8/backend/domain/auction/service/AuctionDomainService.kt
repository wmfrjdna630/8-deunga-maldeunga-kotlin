package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional
class AuctionDomainService(
    private val auctionRepository: AuctionRepository,
) {
    fun save(auction: Auction): Auction = auctionRepository.save(auction)

    @Transactional(readOnly = true)
    fun getById(id: Long): Auction =
        auctionRepository
            .findById(id)
            .orElseThrow { CustomException(ErrorCode.AUCTION_NOT_FOUND) }

    fun delete(auction: Auction) = auctionRepository.delete(auction)
}
