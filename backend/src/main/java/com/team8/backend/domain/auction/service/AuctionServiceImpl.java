package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.auction.repository.AuctionSpecification;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuctionServiceImpl implements AuctionService {

    private final AuctionRepository auctionRepository;
    private final OrderService orderService;
    private final ApplicationEventPublisher eventPublisher; //event->listender 전용 퍼블리셔
    private static final int MAX_PAGE_SIZE = 100;

    @Override
    public Page<AuctionResponse> getAuctions(
            Pageable pageable, String keyword, Long minPrice, Long maxPrice, List<AuctionStatus> statuses) {
        Specification<Auction> spec = AuctionSpecification.notDeleted();

        List<AuctionStatus> allowedStatuses = (statuses == null || statuses.isEmpty())
                ? List.of(AuctionStatus.ONGOING)
                : statuses.stream().filter(s -> s != AuctionStatus.CANCELED).toList();

        if (allowedStatuses.isEmpty()) {
            allowedStatuses = List.of(AuctionStatus.ONGOING);
        }

        spec = spec.and(AuctionSpecification.statusIn(allowedStatuses));

        if (keyword != null && !keyword.isBlank()) {
            spec = spec.and(AuctionSpecification.titleContains(keyword));
        }
        if (minPrice != null) {
            spec = spec.and(AuctionSpecification.minPrice(minPrice));
        }
        if (maxPrice != null) {
            spec = spec.and(AuctionSpecification.maxPrice(maxPrice));
        }
        return auctionRepository.findAll(spec, pageable).map(AuctionResponse::from);
    }

    @Override
    public AuctionResponse getAuction(Long auctionId) {
        Auction auction = auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)
                .orElseThrow(() -> new CustomException(ErrorCode.AUCTION_NOT_FOUND));
        return AuctionResponse.from(auction);
    }

    @Override
    public Page<AuctionResponse> getMyAuctions(Long userId, int page, int size) {
        validatePageRequest(page, size);

        // 판매자가 등록한 경매만 대상으로 필요한 페이지 구간만 조회합니다.
        // startedAt이 같은 데이터가 있어도 Repository 정렬의 auctionId desc 보조 조건으로 목록 순서를 안정화합니다.
        PageRequest pageRequest = PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE));

        return auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(userId, pageRequest)
                .map(AuctionResponse::from);
    }

    private void validatePageRequest(int page, int size) {
        if (page < 0 || size < 1) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    @Override
    public AuctionResponse getMyAuction(Long userId, Long auctionId) {
        Auction auction = auctionRepository.findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.AUCTION_NOT_FOUND));
        return AuctionResponse.from(auction);
    }
}
