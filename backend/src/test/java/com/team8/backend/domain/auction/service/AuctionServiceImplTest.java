package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuctionServiceImplTest {

    @Mock
    private AuctionRepository auctionRepository;

    @Mock
    private OrderService orderService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AuctionServiceImpl auctionService;

    @BeforeEach
    void setUp() {
        auctionService = new AuctionServiceImpl(auctionRepository, orderService, eventPublisher);
    }

    @Nested
    @DisplayName("getAuctions 테스트")
    class GetAuctionsTest {
        @Test
        @DisplayName("성공: 조건에 맞는 경매 목록을 페이징하여 반환한다")
        void success() {
            // Given
            Pageable pageable = PageRequest.of(0, 10);
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(1L);

            Page<Auction> auctionPage = new PageImpl<>(List.of(auction));
            when(auctionRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(auctionPage);

            // When
            Page<AuctionResponse> result = auctionService.getAuctions(pageable, "검색어", 1000L, 5000L, null);

            // Then
            assertThat(result.getContent()).hasSize(1);
            verify(auctionRepository, times(1)).findAll(any(Specification.class), eq(pageable));
        }
    }

    @Nested
    @DisplayName("getAuction 테스트")
    class GetAuctionTest {
        @Test
        @DisplayName("성공: 단건 경매 상세 정보를 반환한다")
        void success() {
            // Given
            Long auctionId = 1L;
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(1L);
            when(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(Optional.of(auction));

            // When
            AuctionResponse response = auctionService.getAuction(auctionId);

            // Then
            assertThat(response).isNotNull();
            verify(auctionRepository).findByAuctionIdAndDeletedAtIsNull(auctionId);
        }

        @Test
        @DisplayName("실패: 경매가 존재하지 않으면 AUCTION_NOT_FOUND 예외가 발생한다")
        void fail_notFound() {
            // Given
            Long auctionId = 999L;
            when(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> auctionService.getAuction(auctionId))
                    .isInstanceOf(CustomException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.AUCTION_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getMyAuctions 테스트")
    class GetMyAuctionsTest {
        @Test
        @DisplayName("성공: 특정 유저가 등록한 경매 목록을 반환한다")
        void success() {
            // Given
            Long userId = 1L;
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(userId);

            when(auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(eq(userId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(auction)));

            // When
            Page<AuctionResponse> responses = auctionService.getMyAuctions(userId, 0, 10);

            // Then
            assertThat(responses.getContent()).hasSize(1);
            verify(auctionRepository).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(eq(userId), any(Pageable.class));
        }
    }

    @Nested
    @DisplayName("getMyAuction 테스트")
    class GetMyAuctionTest {
        @Test
        @DisplayName("성공: 유저 본인이 등록한 특정 경매의 상세 정보를 반환한다")
        void success() {
            // Given
            Long userId = 1L;
            Long auctionId = 10L;
            Auction auction = mock(Auction.class);
            User seller = mock(User.class);
            when(auction.getSeller()).thenReturn(seller);
            when(seller.getUserId()).thenReturn(userId);

            when(auctionRepository.findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId))
                    .thenReturn(Optional.of(auction));

            // When
            AuctionResponse response = auctionService.getMyAuction(userId, auctionId);

            // Then
            assertThat(response).isNotNull();
            verify(auctionRepository).findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId);
        }
    }
}