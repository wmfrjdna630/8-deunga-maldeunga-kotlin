package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuctionDomainServiceTest {

    @Mock
    private AuctionRepository auctionRepository;

    private AuctionDomainService auctionDomainService;

    @BeforeEach
    void setUp() {
        auctionDomainService = new AuctionDomainService(auctionRepository);
    }

    @Nested
    @DisplayName("save 테스트")
    class SaveTest {
        @Test
        @DisplayName("성공: 경매 엔티티를 저장하고 결과물을 반환한다")
        void success() {
            Auction auction = mock(Auction.class);
            when(auctionRepository.save(any(Auction.class))).thenReturn(auction);

            Auction savedAuction = auctionDomainService.save(auction);

            assertThat(savedAuction).isEqualTo(auction);
            verify(auctionRepository, times(1)).save(auction);
        }
    }

    @Nested
    @DisplayName("getById 테스트")
    class GetByIdTest {
        @Test
        @DisplayName("성공: 존재하는 ID로 조회 시 경매 엔티티를 반환한다")
        void success() {
            Long auctionId = 1L;
            Auction auction = mock(Auction.class);
            when(auctionRepository.findById(auctionId)).thenReturn(Optional.of(auction));

            Auction foundAuction = auctionDomainService.getById(auctionId);

            assertThat(foundAuction).isEqualTo(auction);
            verify(auctionRepository, times(1)).findById(auctionId);
        }

        @Test
        @DisplayName("실패: 존재하지 않는 ID로 조회 시 AUCTION_NOT_FOUND CustomException이 발생한다")
        void fail_notFound() {
            Long auctionId = 999L;
            when(auctionRepository.findById(auctionId)).thenReturn(Optional.empty());

            // IllegalArgumentException 검증 대신, CustomException 명세를 검증
            assertThatThrownBy(() -> auctionDomainService.getById(auctionId))
                    .isInstanceOf(CustomException.class)
                    .hasFieldOrPropertyWithValue("errorCode", ErrorCode.AUCTION_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    class DeleteTest {
        @Test
        @DisplayName("성공: 경매 엔티티를 삭제한다")
        void success() {
            Auction auction = mock(Auction.class);

            auctionDomainService.delete(auction);

            verify(auctionRepository, times(1)).delete(auction);
        }
    }
}