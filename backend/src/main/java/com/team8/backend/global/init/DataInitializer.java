package com.team8.backend.global.init;

import com.team8.backend.domain.auction.entity.Auction;
import com.team8.backend.domain.auction.entity.AuctionStatus;
import com.team8.backend.domain.auction.repository.AuctionRepository;
import com.team8.backend.domain.bid.entity.Bid;
import com.team8.backend.domain.bid.repository.BidRepository;
import com.team8.backend.domain.order.entity.Order;
import com.team8.backend.domain.order.repository.OrderRepository;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.entity.UserPermission;
import com.team8.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@Profile("dev")
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final OrderRepository orderRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) return;

        String encodedPassword = passwordEncoder.encode("1234");

        // ── USERS ──────────────────────────────────────────────
        User seller1 = User.create("seller1@test.com", encodedPassword, "판매왕김씨", "서울 강남구");
        seller1.grantPermission(UserPermission.SELLER);
        seller1 = userRepository.save(seller1);

        User seller2 = User.create("seller2@test.com", encodedPassword, "중고천재", "부산 해운대구");
        seller2 = userRepository.save(seller2);

        User buyer1 = User.create("buyer1@test.com", encodedPassword, "입찰러A", "대전 유성구");
        buyer1 = userRepository.save(buyer1);

        User buyer2 = User.create("buyer2@test.com", encodedPassword, "입찰러B", "대구 수성구");
        buyer2 = userRepository.save(buyer2);

        User admin = User.createAdmin("admin@test.com", encodedPassword, "관리자", "서울");
        userRepository.save(admin);

        // ── AUCTIONS ───────────────────────────────────────────
        // 1. 바로 낙찰됨
        Auction auction1 = Auction.builder()
                .seller(seller1)
                .title("아이폰 14")
                .imageUrl("/images/img1.jpg")
                .description("거의 새상품")
                .startPrice(500000L)
                .currentPrice(650000L)
                .lastBidder(buyer1)
                .bidUnit(10000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.of(2026, 4, 10, 10, 0))
                .endedAt(LocalDateTime.of(2026, 4, 20, 10, 0))
                .version(1L)
                .deletedAt(null)
                .build();
        auction1 = auctionRepository.save(auction1);

        // 2. 낙찰 완료
        Auction auction2 = Auction.builder()
                .seller(seller1)
                .title("맥북 프로")
                .imageUrl("/images/img2.jpg")
                .description("M1 16GB")
                .startPrice(1000000L)
                .currentPrice(1300000L)
                .lastBidder(buyer2)
                .bidUnit(50000)
                .status(AuctionStatus.WON)
                .startedAt(LocalDateTime.of(2026, 3, 1, 10, 0))
                .endedAt(LocalDateTime.of(2026, 3, 5, 10, 0))
                .version(2L)
                .deletedAt(null)
                .build();
        auction2 = auctionRepository.save(auction2);

        // 3. 유찰
        Auction auction3 = Auction.builder()
                .seller(seller2)
                .title("갤럭시 탭")
                .imageUrl("/images/img3.jpg")
                .description("사용감 있음")
                .startPrice(300000L)
                .currentPrice(300000L)
                .lastBidder(null)
                .bidUnit(10000)
                .status(AuctionStatus.UNSOLD)
                .startedAt(LocalDateTime.of(2026, 3, 1, 10, 0))
                .endedAt(LocalDateTime.of(2026, 3, 3, 10, 0))
                .version(1L)
                .deletedAt(null)
                .build();
        auctionRepository.save(auction3);

        // 4. 취소 (bid, order에서 미사용)
        Auction auction4 = Auction.builder()
                .seller(seller2)
                .title("에어팟")
                .imageUrl("/images/img4.jpg")
                .description("미개봉")
                .startPrice(150000L)
                .currentPrice(150000L)
                .lastBidder(null)
                .bidUnit(5000)
                .status(AuctionStatus.CANCELED)
                .startedAt(LocalDateTime.of(2026, 4, 1, 10, 0))
                .endedAt(LocalDateTime.of(2026, 4, 2, 10, 0))
                .version(1L)
                .deletedAt(null)
                .build();
        auctionRepository.save(auction4);

        // 5. 입찰이 진행 중인 새로운 경매 
        Auction auction5 = Auction.builder()
                .seller(seller2) // 중고천재가 판매
                .title("아이패드 에어 5세대")
                .imageUrl("/images/img5.jpg")
                .description("거의 안 썼어요. 풀박스입니다.")
                .startPrice(700000L)
                .currentPrice(750000L)
                .lastBidder(buyer1) // 입찰러A가 최고가 입찰 중
                .bidUnit(10000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.of(2026, 4, 15, 10, 0))
                .endedAt(LocalDateTime.of(2026, 4, 28, 10, 0)) // 28일 마감 (넉넉한 기한)
                .version(1L)
                .deletedAt(null)
                .build();
        auctionRepository.save(auction5);

        // 6. 입찰자 없이 진행 중인 경매
        Auction auction6 = Auction.builder()
                .seller(seller1)
                .title("소니 WH-1000XM5 헤드폰")
                .imageUrl("/images/img6.jpg")
                .description("노이즈 캔슬링 최상급, 한 달 사용.")
                .startPrice(200000L)
                .currentPrice(200000L)
                .lastBidder(null)
                .bidUnit(5000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.of(2026, 4, 20, 10, 0))
                .endedAt(LocalDateTime.of(2026, 4, 30, 10, 0))
                .version(1L)
                .deletedAt(null)
                .build();
        auctionRepository.save(auction6);

        // ── BIDS ───────────────────────────────────────────────
        bidRepository.save(new Bid(buyer1, auction1, 510000L, LocalDateTime.of(2026, 4, 10, 11, 0)));
        bidRepository.save(new Bid(buyer2, auction1, 600000L, LocalDateTime.of(2026, 4, 10, 12, 0)));
        bidRepository.save(new Bid(buyer1, auction1, 650000L, LocalDateTime.of(2026, 4, 10, 13, 0)));

        bidRepository.save(new Bid(buyer1, auction2, 1100000L, LocalDateTime.of(2026, 3, 1, 11, 0)));
        bidRepository.save(new Bid(buyer2, auction2, 1200000L, LocalDateTime.of(2026, 3, 2, 12, 0)));
        bidRepository.save(new Bid(buyer2, auction2, 1300000L, LocalDateTime.of(2026, 3, 3, 13, 0)));

        // ── ORDERS ─────────────────────────────────────────────
        // 1. 정상 결제 + 배송 완료
        Order order1 = new Order(
                auction2, buyer2, seller1,
                1300000L, buyer2.getAddress(),
                LocalDateTime.of(2026, 3, 6, 10, 0)
        );
        order1.pay(LocalDateTime.of(2026, 3, 5, 11, 0), "imp_dummy_12345678");
        order1.updateShippingAddress("대구 수성구");
        order1.startDelivery("TRACK1234");
        order1.completeDelivery();
        orderRepository.save(order1);

        // 2. 결제 대기 중 (auction1 자동 생성 됨)
        // 여기서 수동으로 Order를 생성하면 auction1 하나로 2개의 Order가 생성되려 해서 에러 발생
/*        Order order2 = new Order(
                auction1, buyer1, seller1,
                650000L,buyer1.getAddress(),
                LocalDateTime.of(2026, 4, 21, 10, 0)
        );
        orderRepository.save(order2);*/
    }
}
