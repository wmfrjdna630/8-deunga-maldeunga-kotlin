package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AuctionService {
    Page<AuctionResponse> getAuctions(Pageable pageable, String keyword, Long minPrice, Long maxPrice, List<AuctionStatus> statuses);
    AuctionResponse getAuction(Long auctionId);
    // 마이페이지 내 경매 목록은 판매자 기준으로 page/size 페이징 조회합니다.
    Page<AuctionResponse> getMyAuctions(Long userId, int page, int size);
    AuctionResponse getMyAuction(Long userId, Long auctionId);
}
