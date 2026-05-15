package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class AuctionMyPageIntegrationTest {

    @Autowired private AuctionService auctionService;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private UserRepository userRepository;

    private User seller;
    private Auction sellerAuction1;
    private Auction sellerAuction2;
    private Auction sellerAuction3;

    @BeforeEach
    void setUp() {
        auctionRepository.deleteAll();
        userRepository.deleteAll();

        seller = userRepository.save(User.create("auction-my-seller@test.com", "pw", "seller", "Seoul"));
        User otherSeller = userRepository.save(User.create("auction-my-other@test.com", "pw", "other", "Seoul"));

        LocalDateTime sameStartedAt = LocalDateTime.of(2026, 1, 1, 10, 0);

        // startedAt이 같을 때 auctionId desc 보조 정렬까지 확인하기 위해 같은 시간으로 저장한다.
        sellerAuction1 = auctionRepository.save(createAuction(seller, "seller auction 1", sameStartedAt));
        sellerAuction2 = auctionRepository.save(createAuction(seller, "seller auction 2", sameStartedAt));
        sellerAuction3 = auctionRepository.save(createAuction(seller, "seller auction 3", sameStartedAt));

        auctionRepository.save(createAuction(otherSeller, "other seller auction", sameStartedAt.plusDays(1)));

        Auction deleted = createAuction(seller, "deleted seller auction", sameStartedAt.plusDays(2));
        deleted.withdraw();
        auctionRepository.save(deleted);
    }

    @Test
    @DisplayName("로그인 사용자가 seller인 삭제되지 않은 경매만 auctionId 내림차순으로 조회한다")
    void 로그인_사용자가_seller인_삭제되지_않은_경매만_조회한다() {
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 0, 10);

        // startedAt이 같은 데이터에서는 auctionId desc 보조 정렬로 페이지 순서가 안정적으로 유지되어야 합니다.
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent())
                .extracting(AuctionResponse::auctionId)
                .containsExactly(
                        sellerAuction3.getAuctionId(),
                        sellerAuction2.getAuctionId(),
                        sellerAuction1.getAuctionId()
                );
        assertThat(result.getContent())
                .extracting(AuctionResponse::title)
                .doesNotContain("other seller auction", "deleted seller auction");
        assertThat(result.getContent())
                .extracting(AuctionResponse::deletedAt)
                .containsOnlyNulls();
    }

    @Test
    @DisplayName("다른 사용자가 등록한 경매는 조회되지 않는다")
    void 다른_사용자가_등록한_경매는_조회되지_않는다() {
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 0, 10);

        assertThat(result.getContent())
                .extracting(AuctionResponse::sellerId)
                .containsOnly(seller.getUserId());
        assertThat(result.getContent())
                .extracting(AuctionResponse::title)
                .doesNotContain("other seller auction");
    }

    @Test
    @DisplayName("page=0 size=2이면 첫 페이지 2건과 total 정보를 반환한다")
    void page_0_size_2이면_첫_페이지_2건과_total_정보를_반환한다() {
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 0, 2);

        // content는 현재 페이지 크기만큼만 내려오지만 totalElements는 삭제/타 판매자 제외 후 전체 건수를 의미합니다.
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.getContent())
                .extracting(AuctionResponse::auctionId)
                .containsExactly(sellerAuction3.getAuctionId(), sellerAuction2.getAuctionId());
    }

    @Test
    @DisplayName("page=1 size=2이면 두 번째 페이지 1건을 반환한다")
    void page_1_size_2이면_두_번째_페이지_1건을_반환한다() {
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 1, 2);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().auctionId()).isEqualTo(sellerAuction1.getAuctionId());
    }

    @Test
    @DisplayName("size가 100보다 크면 100으로 제한한다")
    void size가_100보다_크면_100으로_제한한다() {
        Page<AuctionResponse> result = auctionService.getMyAuctions(seller.getUserId(), 0, 101);

        assertThat(result.getSize()).isEqualTo(100);
        assertThat(result.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    void page가_음수이면_invalid_request_예외가_발생한다() {
        assertThatThrownBy(() -> auctionService.getMyAuctions(seller.getUserId(), -1, 10))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    @DisplayName("size가 1보다 작으면 INVALID_REQUEST 예외가 발생한다")
    void size가_1보다_작으면_invalid_request_예외가_발생한다() {
        assertThatThrownBy(() -> auctionService.getMyAuctions(seller.getUserId(), 0, 0))
                .isInstanceOf(CustomException.class)
                .extracting(e -> ((CustomException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    private Auction createAuction(User seller, String title, LocalDateTime startedAt) {
        return Auction.builder()
                .seller(seller)
                .title(title)
                .imageUrl("/img.jpg")
                .description("test auction")
                .startPrice(1_000L)
                .currentPrice(1_000L)
                .bidUnit(100)
                .status(AuctionStatus.ONGOING)
                .startedAt(startedAt)
                .endedAt(startedAt.plusDays(1))
                .build();
    }
}
