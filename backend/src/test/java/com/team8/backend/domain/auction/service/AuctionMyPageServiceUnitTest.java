package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuctionMyPageServiceUnitTest {

    private final AuctionRepository auctionRepository = mock(AuctionRepository.class);
    private final OrderService orderService = mock(OrderService.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final AuctionServiceImpl auctionService = new AuctionServiceImpl(
            auctionRepository,
            orderService,
            eventPublisher
    );

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    void page가_음수이면_예외가_발생한다() {
        Long sellerId = 1L;

        assertThatThrownBy(() -> auctionService.getMyAuctions(sellerId, -1, 10))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    void size가_0이면_예외가_발생한다() {
        Long sellerId = 1L;

        assertThatThrownBy(() -> auctionService.getMyAuctions(sellerId, 0, 0))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    void size가_최대값보다_크면_100으로_제한한다() {
        Long sellerId = 1L;
        when(auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        auctionService.getMyAuctions(sellerId, 0, 101);

        // Service의 최대 size 제한이 Repository에 전달되는 Pageable에 반영되는지 확인합니다.
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auctionRepository).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("로그인 사용자 ID와 page 조건으로 내 경매 Repository 메서드를 호출한다")
    void 로그인_사용자_id와_page_조건으로_repository를_호출한다() {
        Long sellerId = 1L;
        when(auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        auctionService.getMyAuctions(sellerId, 2, 20);

        // Controller에서 넘어온 page/size 조건이 판매자 기준 Repository 조회로 그대로 이어지는지 검증합니다.
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auctionRepository).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("Repository의 Auction Page를 AuctionResponse Page로 변환한다")
    void auction_page를_auction_response_page로_변환한다() {
        Long sellerId = 1L;
        Auction auction = mockAuction(sellerId, "내 경매");
        when(auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(auction)));

        Page<AuctionResponse> result = auctionService.getMyAuctions(sellerId, 0, 10);

        // 기존 AuctionResponse DTO 구조는 유지하고 Page 컨테이너만 적용되는지 확인합니다.
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().sellerId()).isEqualTo(sellerId);
        assertThat(result.getContent().getFirst().title()).isEqualTo("내 경매");
    }

    private Auction mockAuction(Long sellerId, String title) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);
        User seller = mock(User.class);
        Auction auction = mock(Auction.class);

        when(seller.getUserId()).thenReturn(sellerId);
        when(auction.getAuctionId()).thenReturn(10L);
        when(auction.getSeller()).thenReturn(seller);
        when(auction.getTitle()).thenReturn(title);
        when(auction.getImageUrl()).thenReturn("/img.jpg");
        when(auction.getDescription()).thenReturn("test auction");
        when(auction.getStartPrice()).thenReturn(1_000L);
        when(auction.getCurrentPrice()).thenReturn(1_000L);
        when(auction.getLastBidder()).thenReturn(null);
        when(auction.getBidUnit()).thenReturn(100);
        when(auction.getStatus()).thenReturn(AuctionStatus.ONGOING);
        when(auction.getStartedAt()).thenReturn(now);
        when(auction.getEndedAt()).thenReturn(now.plusDays(1));
        when(auction.getVersion()).thenReturn(0L);
        when(auction.getDeletedAt()).thenReturn(null);

        return auction;
    }
}
