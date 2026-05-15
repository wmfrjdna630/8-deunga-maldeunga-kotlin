package com.team8.backend.domain.bid.controller;

import com.team8.backend.domain.bid.dto.MyBidResponse;
import com.team8.backend.domain.bid.service.BidService;
import com.team8.backend.global.response.ApiResponse;
import com.team8.backend.global.response.PageResponse;
import com.team8.backend.global.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bids")
@RequiredArgsConstructor
public class BidQueryController {

    private final BidService bidService;

    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public ApiResponse<PageResponse<MyBidResponse>> getMyBids(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        // 내 입찰 목록은 마이페이지에서 page/size 기반 페이징 응답으로 내려줍니다.
        // 응답 DTO 내용은 기존 MyBidResponse를 유지하고, 목록 메타데이터만 PageResponse로 감쌉니다.
        Page<MyBidResponse> myBids = bidService.getMyBids(userDetails.getUserId(), page, size);
        return ApiResponse.success(PageResponse.from(myBids));
    }

    @Operation(security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me/{auctionId}")
    public ApiResponse<List<MyBidResponse>> getMyBidHistory(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long auctionId) {
        return ApiResponse.success(bidService.getMyBidHistory(userDetails.getUserId(), auctionId));
    }
}
