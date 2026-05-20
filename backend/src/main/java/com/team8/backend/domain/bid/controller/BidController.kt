package com.team8.backend.domain.bid.controller

import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.dto.BidResponse
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.security.CustomUserDetails
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

// bidRequest 관련 부분 valid 추가필요

@RestController
@RequestMapping("/api/auctions")
class BidController(
    private val bidService: BidService,
) {
    @Operation(summary = "입찰 (기존)", security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/bids")
    fun createBid(
        @RequestBody request: @Valid BidRequest,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ResponseEntity<ApiResponse<BidResponse>> {
        val bidResponse = bidService.createBid(userDetails.userId, request)
        return ResponseEntity.ok(ApiResponse.success(bidResponse))
    }

    @Operation(summary = "입찰 (원자 UPDATE)", security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/bids/atomic")
    fun createBidAtomic(
//        @Valid @RequestBody request: BidRequest,
        @RequestBody request: BidRequest,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
    ): ResponseEntity<ApiResponse<BidResponse>> {
        val bidResponse = bidService.createBidAtomic(userDetails.userId, request)
        return ResponseEntity.ok(ApiResponse.success(bidResponse))
    }

    @GetMapping("/{auctionId}/bids")
    fun getAuctionBids(
        @PathVariable auctionId: Long,
    ): ResponseEntity<ApiResponse<List<BidResponse>>> {
        val bids = bidService.getAuctionBids(auctionId)
        return ResponseEntity.ok(
            ApiResponse.success(bids),
        )
    }
}
