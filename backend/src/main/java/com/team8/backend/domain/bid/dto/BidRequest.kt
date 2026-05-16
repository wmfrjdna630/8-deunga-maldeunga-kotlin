package com.team8.backend.domain.bid.dto

//TODO: 검증 어노테이션 추가 예정

@JvmRecord
data class BidRequest(
    @JvmField val auctionId: Long,
    @JvmField val bidPrice: Long
) 