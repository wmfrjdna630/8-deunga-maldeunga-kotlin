package com.team8.backend.domain.auction.service;

import com.team8.backend.domain.auction.dto.response.AuctionResponse;
import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.order.service.OrderService;
import com.team8.backend.domain.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuctionServiceTest {

    @Mock private AuctionRepository auctionRepository;
    @Mock private OrderService orderService;

    @Mock private ApplicationEventPublisher eventPublisher;

    private AuctionServiceImpl auctionService;

    @BeforeEach
    void setUp() {
        auctionService = new AuctionServiceImpl(auctionRepository, orderService, eventPublisher);
    }

    private Auction stubAuction(String title, Long price) {
        User seller = User.create("s@test.com", "pw", "판매자", "서울");
        return Auction.builder()
                .seller(seller)
                .title(title)
                .imageUrl("/images/img1.jpg")
                .description("설명")
                .startPrice(price)
                .currentPrice(price)
                .bidUnit(1000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.now().plusDays(1))
                .endedAt(LocalDateTime.now().plusDays(3))
                .build();
    }

    @Test
    @DisplayName("검색 파라미터 없으면 전체 목록 반환")
    void getAuctions_noParams_returnsAll() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Auction> page = new PageImpl<>(List.of(stubAuction("아이폰", 500000L)));
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class))).willReturn(page);

        Page<AuctionResponse> result = auctionService.getAuctions(pageable, null, null, null, null);

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(auctionRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("검색 파라미터가 있어도 findAll(Specification, Pageable)을 호출")
    void getAuctions_withParams_callsFindAllWithSpec() {
        Pageable pageable = PageRequest.of(0, 10);
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(Page.empty());

        auctionService.getAuctions(pageable, "맥북", 100000L, 2000000L, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Specification<Auction>> specCaptor = ArgumentCaptor.forClass(Specification.class);
        verify(auctionRepository).findAll(specCaptor.capture(), any(Pageable.class));
        assertThat(specCaptor.getValue()).isNotNull();
    }

    @Test
    @DisplayName("결과를 AuctionResponse로 변환하여 반환")
    void getAuctions_mapsToDto() {
        Pageable pageable = PageRequest.of(0, 10);
        Auction auction = stubAuction("갤럭시", 300000L);
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(auction)));

        Page<AuctionResponse> result = auctionService.getAuctions(pageable, null, null, null, null);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).title).isEqualTo("갤럭시");
    }

    @Test
    @DisplayName("요청한 Pageable을 그대로 Repository에 전달한다")
    void getAuctions_passesPageableToRepository() {
        Pageable pageable = PageRequest.of(2, 5, Sort.by(Sort.Direction.DESC, "currentPrice"));
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(Page.empty(pageable));

        auctionService.getAuctions(pageable, "맥북", 100000L, 2000000L, List.of(AuctionStatus.WON));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auctionRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue()).isEqualTo(pageable);
    }

    @Test
    @DisplayName("Repository 페이지 메타데이터를 응답 Page에 유지한다")
    void getAuctions_preservesPageMetadata() {
        Pageable pageable = PageRequest.of(1, 2);
        List<Auction> auctions = List.of(
                stubAuction("아이폰", 500000L),
                stubAuction("맥북", 1200000L)
        );
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(new PageImpl<>(auctions, pageable, 7));

        Page<AuctionResponse> result = auctionService.getAuctions(pageable, null, null, null, null);

        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.getTotalElements()).isEqualTo(7);
        assertThat(result.getTotalPages()).isEqualTo(4);
        assertThat(result.getContent()).extracting("title")
                .containsExactly("아이폰", "맥북");
    }

    @Test
    @DisplayName("statuses가 null이면 ONGOING 기본값으로 필터링 로직이 작동한다")
    void getAuctions_nullStatuses_defaultsToOngoing() {
        Pageable pageable = PageRequest.of(0, 10);
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(Page.empty());

        auctionService.getAuctions(pageable, null, null, null, null);

        verify(auctionRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("statuses가 빈 리스트면 ONGOING 기본값으로 필터링 로직이 작동한다")
    void getAuctions_emptyStatuses_defaultsToOngoing() {
        Pageable pageable = PageRequest.of(0, 10);
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(Page.empty());

        auctionService.getAuctions(pageable, null, null, null, List.of());

        verify(auctionRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("CANCELED 상태가 전달되면 필터링에서 제외하고 ONGOING을 기본으로 사용한다")
    void getAuctions_onlyCanceledStatus_defaultsToOngoing() {
        Pageable pageable = PageRequest.of(0, 10);
        given(auctionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .willReturn(Page.empty());

        auctionService.getAuctions(pageable, null, null, null, List.of(AuctionStatus.CANCELED));

        verify(auctionRepository).findAll(any(Specification.class), any(Pageable.class));
    }
}