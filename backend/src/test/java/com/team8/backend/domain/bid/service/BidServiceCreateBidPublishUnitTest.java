package com.team8.backend.domain.bid.service;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.bid.dto.BidRequest;
import com.team8.backend.domain.bid.dto.BidResponse;
import com.team8.backend.domain.bid.entity.Bid;
import com.team8.backend.domain.bid.event.BidEvent;
import com.team8.backend.domain.bid.repository.BidRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

/**
 * {@link BidService#createBid} 성공 시 {@link ApplicationEventPublisher#publishEvent(Object)} 로
 * {@link BidEvent} 가 반드시 한 번 나가는지, 필드가 실시간 구독자가 기대하는 형태인지 검증합니다.
 * <p>
 * {@link BidServiceTest} 의 {@link org.springframework.boot.test.context.SpringBootTest} 버전에서는
 * 이벤트 퍼블리셔가 목으로 완전 대체되지 않을 수 있어, 본 클래스는 순수 Mockito 로 계약만 고립 검증합니다.
 */
@ExtendWith(MockitoExtension.class)
// 경매 mock 에서 일부 getter(연장 분기 등)는 실행 경로에 따라 호출되지 않아 strict stubbing 이 깨질 수 있습니다.
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("BidService createBid → BidEvent 발행 (단위)")
class BidServiceCreateBidPublishUnitTest {

    private static final long AUCTION_ID = 10L;
    private static final long USER_ID = 2L;
    private static final LocalDateTime FIXED_END = LocalDateTime.now().plusDays(1);

    @Mock
    private BidRepository bidRepository;
    @Mock
    private AuctionRepository auctionRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private BidService bidService;

    private User seller;
    private User bidder;
    private Auction auction;

    @BeforeEach
    void setUp() {
        seller = mockUser(1L, "seller");
        bidder = mockUser(USER_ID, "bidder");
        auction = mockAuction(AUCTION_ID, seller, bidder, 1000L, 500L, FIXED_END.plusMinutes(30));
    }

    @Test
    @DisplayName("정상 입찰 시 BidEvent 한 건 publish (경매 ID·가격·입찰자·닉네임)")
    void createBid_publishesBidEventForRealtimePipeline() {
        BidRequest req = new BidRequest(AUCTION_ID, 2000L);
        given(auctionRepository.findByAuctionIdAndDeletedAtIsNull(AUCTION_ID)).willReturn(Optional.of(auction));
        given(userRepository.getReferenceById(USER_ID)).willReturn(bidder);
        given(bidRepository.save(any(Bid.class))).willAnswer(invocation -> invocation.getArgument(0));

        BidResponse result = bidService.createBid(USER_ID, req);

        assertThat(result).isNotNull();

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue()).isInstanceOf(BidEvent.class);
        BidEvent published = (BidEvent) captor.getValue();
        assertThat(published.getAuctionId()).isEqualTo(AUCTION_ID);
        assertThat(published.getBidPrice()).isEqualTo(2000L);
        assertThat(published.getBidderId()).isEqualTo(USER_ID);
        assertThat(published.getNickname()).isEqualTo("bidder");
        assertThat(published.getBidedAt()).isNotBlank();
    }

    private static User mockUser(Long userId, String nickname) {
        User user = mock(User.class);
        when(user.getUserId()).thenReturn(userId);
        when(user.getNickname()).thenReturn(nickname);
        when(user.getCreatedAt()).thenReturn(FIXED_END);
        return user;
    }

    private static Auction mockAuction(
            Long auctionId,
            User seller,
            User lastBidder,
            long currentPrice,
            long bidUnit,
            LocalDateTime endedAt) {
        Auction auction = mock(Auction.class);
        when(auction.getAuctionId()).thenReturn(auctionId);
        when(auction.getSeller()).thenReturn(seller);
        when(auction.getCurrentPrice()).thenReturn(currentPrice);
        when(auction.getBidUnit()).thenReturn(Math.toIntExact(bidUnit));
        when(auction.getEndedAt()).thenReturn(endedAt);
        when(auction.getStatus()).thenReturn(AuctionStatus.ONGOING);
        when(auction.getLastBidder()).thenReturn(lastBidder);
        return auction;
    }
}
