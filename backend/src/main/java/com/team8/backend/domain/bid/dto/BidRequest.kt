package com.team8.backend.domain.bid.dto

//검증 어노테이션 추가 필요

@JvmRecord
data class BidRequest(
    @JvmField val auctionId: Long,
    @JvmField val bidPrice: Long
) 