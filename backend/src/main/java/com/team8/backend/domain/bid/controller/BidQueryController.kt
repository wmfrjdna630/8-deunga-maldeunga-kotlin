package com.team8.backend.domain.bid.controller

import com.team8.backend.domain.bid.dto.MyBidResponse
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.global.response.ApiResponse
import com.team8.backend.global.response.PageResponse
import com.team8.backend.global.security.CustomUserDetails
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/bids")
class BidQueryController(
    private val bidService: BidService,
) {

    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me")
    fun getMyBids(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int,
    ): ApiResponse<PageResponse<MyBidResponse>> {
        // 내 입찰 목록은 마이페이지에서 page/size 기반 페이지 응답으로 내려줍니다.
        // 응답 DTO 내용은 기존 MyBidResponse를 유지하고, 목록 메타데이터만 PageResponse로 감쌉니다.
        val myBids = bidService.getMyBids(userDetails.userId, page, size)
        return ApiResponse.success(PageResponse.from(myBids))
    }

    @Operation(security = [SecurityRequirement(name = "bearerAuth")])
    @GetMapping("/me/{auctionId}")
    fun getMyBidHistory(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        @PathVariable auctionId: Long,
    ): ApiResponse<List<MyBidResponse>> =
        ApiResponse.success(bidService.getMyBidHistory(userDetails.userId, auctionId))
}
