package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuctionServiceIntegrationTest {

    @Autowired private AuctionService auctionService;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private UserRepository userRepository;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = userRepository.save(User.create("query@test.com", "pw", "판매자", "서울"));

        // 테스트용 데이터 셋업
        saveAuction("아이폰 15", 1000000L, AuctionStatus.ONGOING, null);
        saveAuction("맥북 프로", 2000000L, AuctionStatus.ONGOING, null);
        saveAuction("갤럭시 S24", 800000L, AuctionStatus.WON, null);
        saveAuction("삭제된 물건", 500000L, AuctionStatus.ONGOING, LocalDateTime.now());
    }

    private void saveAuction(String title, Long price, AuctionStatus status, LocalDateTime deletedAt) {
        auctionRepository.save(Auction.builder()
                .seller(seller)
                .title(title)
                .description("설명")
                .startPrice(price)
                .currentPrice(price)
                .bidUnit(1000)
                .status(status)
                .startedAt(LocalDateTime.now())
                .endedAt(LocalDateTime.now().plusDays(1))
                .deletedAt(deletedAt)
                .build());
    }

    @Test
    @DisplayName("통합: 키워드 검색 시 제목에 포함된 경매만 조회되어야 한다")
    void getAuctions_filterByKeyword() {
        // When
        Page<AuctionResponse> result = auctionService.getAuctions(
                PageRequest.of(0, 10), "아이폰", null, null, null);

        // Then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).title()).isEqualTo("아이폰 15");
    }

    @Test
    @DisplayName("통합: 가격 범위 지정 시 범위 내의 경매만 조회되어야 한다")
    void getAuctions_filterByPriceRange() {
        // When: 80만원 ~ 150만원 사이 조회
        Page<AuctionResponse> result = auctionService.getAuctions(
                PageRequest.of(0, 10), null, 800000L, 1500000L, List.of(AuctionStatus.ONGOING, AuctionStatus.WON));

        // Then: 아이폰(100만), 갤럭시(80만) 조회되어야 함
        assertThat(result.getContent()).hasSize(2);
    }

    @Test
    @DisplayName("통합: Soft Delete된 데이터는 목록 조회에서 제외되어야 한다")
    void getAuctions_excludeDeleted() {
        // When
        Page<AuctionResponse> result = auctionService.getAuctions(
                PageRequest.of(0, 10), null, null, null, List.of(AuctionStatus.ONGOING));

        // Then: 삭제된 물건을 제외한 아이폰, 맥북만 나와야 함 (총 2개)
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).noneMatch(a -> a.title().equals("삭제된 물건"));
    }

    @Test
    @DisplayName("통합: 판매자 본인의 경매 목록을 정확히 가져온다")
    void getMyAuctions_success() {
        // When
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 0, 10);

        // Then: 삭제된 물건 제외 총 3개 (아이폰, 맥북, 갤럭시)
        assertThat(result.getContent()).hasSize(3);
    }
}