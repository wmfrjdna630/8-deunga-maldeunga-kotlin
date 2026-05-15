package com.team8.backend.domain.auction.facade;

import com.team8.backend.domain.auction.dto.ImageFile;
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest;
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest;
import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.auction.service.ImageService;
import com.team8.backend.domain.order.repository.OrderRepository;
import com.team8.backend.domain.order.scheduler.OrderScheduler;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuctionFacadeTest {

    @Autowired private AuctionFacade auctionFacade;
    @Autowired private AuctionRepository auctionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private EntityManager entityManager;

    @MockitoBean private ImageService imageService;
    @MockitoBean private OrderScheduler orderScheduler;

    private User seller;
    private ImageFile mockImage;
    private final String dummyImageUrl = "http://s3.url/test.jpg";

    @BeforeEach
    void setUp() {
        seller = userRepository.save(User.create("seller@test.com", "pw", "판매자", "서울"));
        mockImage = new ImageFile(
                new ByteArrayInputStream("test content".getBytes()),
                "test.jpg",
                "image/jpeg",
                12L
        );
        when(imageService.upload(any(), anyString())).thenReturn(dummyImageUrl);
    }

    @Test
    @DisplayName("통합: 경매 등록 후 DB에 정상 저장되는지 확인")
    void createAuction_Integration() {
        AuctionCreateRequest request = new AuctionCreateRequest(
                "테스트 경매", "설명", 10000L, 1000,
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2)
        );

        AuctionResponse response = auctionFacade.createAuction(seller.getUserId(), request, mockImage);

        Auction saved = auctionRepository.findById(response.auctionId).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("테스트 경매");
        assertThat(saved.getImageUrl()).isEqualTo(dummyImageUrl);
    }

    @Test
    @DisplayName("통합: 경매 수정 시 DB 데이터가 변경되는지 확인")
    void updateAuction_Integration() {
        Auction auction = auctionRepository.save(Auction.builder()
                .title("원래 제목")
                .seller(seller)
                .imageUrl(dummyImageUrl) // 널 방어벽을 위해 가짜 이미지 주소 주입
                .status(AuctionStatus.ONGOING)
                .startPrice(10000L)
                .currentPrice(10000L)
                .bidUnit(1000)
                .startedAt(LocalDateTime.now())
                .endedAt(LocalDateTime.now().plusDays(1))
                .build());

        AuctionUpdateRequest updateRequest = new AuctionUpdateRequest(
                "수정된 제목", "수정된 설명", null, 20000L, 2000, 1L
        );

        auctionFacade.updateAuction(seller.getUserId(), auction.getAuctionId(), updateRequest, null);

        Auction updated = auctionRepository.findById(auction.getAuctionId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("수정된 제목");
        assertThat(updated.getStartPrice()).isEqualTo(20000L);
    }

    @Test
    @DisplayName("통합: 경매 삭제 시 Soft Delete가 작동하는지 확인")
    void deleteAuction_Integration() {
        Auction auction = auctionRepository.save(Auction.builder()
                .title("삭제될 경매")
                .seller(seller)
                .imageUrl(dummyImageUrl) // 널 방어벽을 위해 가짜 이미지 주소 주입
                .status(AuctionStatus.ONGOING)
                .startPrice(10000L)
                .currentPrice(10000L)
                .bidUnit(1000)
                .startedAt(LocalDateTime.now())
                .endedAt(LocalDateTime.now().plusDays(1))
                .build());

        auctionFacade.deleteAuction(seller.getUserId(), auction.getAuctionId());

        Auction found = auctionRepository.findById(auction.getAuctionId()).orElse(null);
        assertThat(found == null || found.getDeletedAt() != null).isTrue();
    }

    @Test
    @DisplayName("통합: 경매 마감 시 낙찰자가 있으면 주문이 생성되는지 확인")
    void closeAuction_Integration() {
        // 1. Given
        User bidder = userRepository.save(User.create("bidder_win@test.com", "pw", "입찰자", "경기"));

        Auction auction = Auction.builder()
                .title("마감 테스트")
                .seller(seller)
                .imageUrl(dummyImageUrl) // 향후를 위해 일관성 있게 주입 추가
                .lastBidder(bidder)
                .currentPrice(15000L)
                .startPrice(10000L)
                .bidUnit(1000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.now().minusDays(1))
                .endedAt(LocalDateTime.now().minusMinutes(1))
                .build();

        Auction savedAuction = auctionRepository.saveAndFlush(auction);
        Long auctionId = savedAuction.getAuctionId();

        TestTransaction.flagForCommit();
        TestTransaction.end();

        // 3. When
        auctionFacade.closeAuction(auctionId);

        // 4. Then
        TestTransaction.start();

        Auction result = auctionRepository.findById(auctionId).orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AuctionStatus.WON);

        boolean orderExists = orderRepository.findAll().stream()
                .anyMatch(order -> order.getAuction().getAuctionId().equals(auctionId));
        assertThat(orderExists).isTrue();
    }
}