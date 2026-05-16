package com.team8.backend.domain.bid.service;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.bid.dto.MyBidResponse;
import com.team8.backend.domain.bid.entity.Bid;
import com.team8.backend.domain.bid.repository.BidRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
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
class BidMyPageServiceUnitTest {

    private final BidRepository bidRepository = mock(BidRepository.class);
    private final AuctionRepository auctionRepository = mock(AuctionRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final BidService bidService = new BidService(
            bidRepository,
            auctionRepository,
            userRepository,
            eventPublisher
    );

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    void page가_음수이면_예외가_발생한다() {
        Long userId = 1L;

        assertThatThrownBy(() -> bidService.getMyBids(userId, -1, 10))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    void size가_0이면_예외가_발생한다() {
        Long userId = 1L;

        assertThatThrownBy(() -> bidService.getMyBids(userId, 0, 0))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    void size가_최대값보다_크면_100으로_제한한다() {
        Long userId = 1L;
        when(bidRepository.findLatestByBidderUserId(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        bidService.getMyBids(userId, 0, 101);

        // Service가 page/size를 검증한 뒤 최대 size 100을 적용해 Repository로 넘기는지 확인합니다.
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(bidRepository).findLatestByBidderUserId(eq(userId), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
    }

    @Test
    @DisplayName("로그인 사용자 ID와 page 조건으로 최신 입찰 Repository 메서드를 호출한다")
    void 로그인_사용자_id와_page_조건으로_repository를_호출한다() {
        Long userId = 1L;
        when(bidRepository.findLatestByBidderUserId(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        bidService.getMyBids(userId, 2, 20);

        // 로그인 사용자 ID와 page 조건이 경매별 최신 입찰 조회 Repository 메서드로 전달되는지 검증합니다.
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(bidRepository).findLatestByBidderUserId(eq(userId), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("Repository의 Bid Page를 MyBidResponse Page로 변환한다")
    void bid_page를_my_bid_response_page로_변환한다() {
        Long userId = 1L;
        Bid bid = mockBid(userId, 10L, 2_000L);
        when(bidRepository.findLatestByBidderUserId(eq(userId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(bid)));

        Page<MyBidResponse> result = bidService.getMyBids(userId, 0, 10);

        // 기존 MyBidResponse DTO 구조는 유지하고 Page 컨테이너만 적용되는지 확인합니다.
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getAuctionId()).isEqualTo(10L);
        assertThat(result.getContent().getFirst().getMyBidPrice()).isEqualTo(2_000L);
    }

    private Bid mockBid(Long bidderId, Long auctionId, Long bidPrice) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 1, 12, 0);
        User bidder = mock(User.class);
        User seller = mockUser(99L, "seller");
        Auction auction = mock(Auction.class);
        Bid bid = mock(Bid.class);

        when(bidder.getUserId()).thenReturn(bidderId);
        when(auction.getAuctionId()).thenReturn(auctionId);
        when(auction.getTitle()).thenReturn("테스트 경매");
        when(auction.getImageUrl()).thenReturn("/img.jpg");
        when(auction.getCurrentPrice()).thenReturn(3_000L);
        when(auction.getStatus()).thenReturn(AuctionStatus.ONGOING);
        when(auction.getSeller()).thenReturn(seller);
        when(auction.getLastBidder()).thenReturn(bidder);
        when(auction.getEndedAt()).thenReturn(now.plusDays(1));

        when(bid.getBidId()).thenReturn(1L);
        when(bid.getAuction()).thenReturn(auction);
        when(bid.getBidPrice()).thenReturn(bidPrice);
        when(bid.getBidedAt()).thenReturn(now);

        return bid;
    }

    private User mockUser(Long userId, String nickname) {
        User user = mock(User.class);
        when(user.getUserId()).thenReturn(userId);
        when(user.getNickname()).thenReturn(nickname);
        return user;
    }
}
