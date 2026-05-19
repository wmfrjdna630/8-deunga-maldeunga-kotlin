package com.team8.backend.global.init

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.context.annotation.Profile
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
@Profile("dev")
class DataInitializer(
    private val userRepository: UserRepository,
    private val auctionRepository: AuctionRepository,
    private val bidRepository: BidRepository,
    private val orderRepository: OrderRepository,
    private val passwordEncoder: PasswordEncoder,
) : ApplicationRunner {
    @Transactional
    override fun run(args: ApplicationArguments) {
        if (userRepository.count() > 0) return

        val encodedPassword = passwordEncoder.encode("1234") ?: throw IllegalStateException("Password encoding failed")

        // ── USERS (전부 val로 변경) ──────────────────────────────
        // .apply 블록 안에서 권한을 준 뒤, 통째로 빌려다 save()에 집어넣어 val로 확정!
        val seller1 =
            userRepository.save(
                User.create("seller1@test.com", encodedPassword, "판매왕김씨", "서울 강남구").apply {
                    grantPermission(UserPermission.SELLER)
                },
            )

        val seller2 = userRepository.save(User.create("seller2@test.com", encodedPassword, "중고천재", "부산 해운대구"))
        val buyer1 = userRepository.save(User.create("buyer1@test.com", encodedPassword, "입찰러A", "대전 유성구"))
        val buyer2 = userRepository.save(User.create("buyer2@test.com", encodedPassword, "입찰러B", "대구 수성구"))
        val admin = userRepository.save(User.createAdmin("admin@test.com", encodedPassword, "관리자", "서울"))

        // ── AUCTIONS (전부 val로 변경 및 save() 결과 직배송) ─────────────────
        // 1. 바로 낙찰됨
        val auction1 =
            auctionRepository.save(
                Auction(
                    null,
                    seller1,
                    "아이폰 14",
                    "/images/img1.jpg",
                    "거의 새상품",
                    500000L,
                    650000L,
                    buyer1,
                    10000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.of(2026, 4, 10, 10, 0),
                    LocalDateTime.of(2026, 4, 20, 10, 0),
                    1L,
                    null,
                ),
            )

        // 2. 낙찰 완료
        val auction2 =
            auctionRepository.save(
                Auction(
                    null,
                    seller1,
                    "맥북 프로",
                    "/images/img2.jpg",
                    "M1 16GB",
                    1000000L,
                    1300000L,
                    buyer2,
                    50000,
                    AuctionStatus.WON,
                    LocalDateTime.of(2026, 3, 1, 10, 0),
                    LocalDateTime.of(2026, 3, 5, 10, 0),
                    2L,
                    null,
                ),
            )

        // 3. 유찰
        val auction3 =
            auctionRepository.save(
                Auction(
                    null,
                    seller2,
                    "갤럭시 탭",
                    "/images/img3.jpg",
                    "사용감 있음",
                    300000L,
                    300000L,
                    null,
                    10000,
                    AuctionStatus.UNSOLD,
                    LocalDateTime.of(2026, 3, 1, 10, 0),
                    LocalDateTime.of(2026, 3, 3, 10, 0),
                    1L,
                    null,
                ),
            )

        // 4. 취소
        val auction4 =
            auctionRepository.save(
                Auction(
                    null,
                    seller2,
                    "에어팟",
                    "/images/img4.jpg",
                    "미개봉",
                    150000L,
                    150000L,
                    null,
                    5000,
                    AuctionStatus.CANCELED,
                    LocalDateTime.of(2026, 4, 1, 10, 0),
                    LocalDateTime.of(2026, 4, 2, 10, 0),
                    1L,
                    null,
                ),
            )

        // 5. 입찰이 진행 중인 새로운 경매
        val auction5 =
            auctionRepository.save(
                Auction(
                    null,
                    seller2,
                    "아이패드 에어 5세대",
                    "/images/img5.jpg",
                    "거의 안 썼어요. 풀박스입니다.",
                    700000L,
                    750000L,
                    buyer1,
                    10000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.of(2026, 4, 15, 10, 0),
                    LocalDateTime.of(2026, 4, 28, 10, 0),
                    1L,
                    null,
                ),
            )

        // 6. 입찰자 없이 진행 중인 경매
        val auction6 =
            auctionRepository.save(
                Auction(
                    null,
                    seller1,
                    "소니 WH-1000XM5 헤드폰",
                    "/images/img6.jpg",
                    "노이즈 캔슬링 최상급, 한 달 사용.",
                    200000L,
                    200000L,
                    null,
                    5000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.of(2026, 4, 20, 10, 0),
                    LocalDateTime.of(2026, 4, 30, 10, 0),
                    1L,
                    null,
                ),
            )

        // ── BIDS (아래 연산문들은 위에서 벼려진 확실한 val 변수들을 그대로 흡수합니다) ──
        bidRepository.save(Bid(buyer1, auction1, 510000L, LocalDateTime.of(2026, 4, 10, 11, 0)))
        bidRepository.save(Bid(buyer2, auction1, 600000L, LocalDateTime.of(2026, 4, 10, 12, 0)))
        bidRepository.save(Bid(buyer1, auction1, 650000L, LocalDateTime.of(2026, 4, 10, 13, 0)))

        bidRepository.save(Bid(buyer1, auction2, 1100000L, LocalDateTime.of(2026, 3, 1, 11, 0)))
        bidRepository.save(Bid(buyer2, auction2, 1200000L, LocalDateTime.of(2026, 3, 2, 12, 0)))
        bidRepository.save(Bid(buyer2, auction2, 1300000L, LocalDateTime.of(2026, 3, 3, 13, 0)))

        // ── ORDERS ─────────────────────────────────────────────
        val order1 =
            Order(
                auction2,
                buyer2,
                seller1,
                1300000L,
                buyer2.address,
                LocalDateTime.of(2026, 3, 6, 10, 0),
            )
        order1.pay(LocalDateTime.of(2026, 3, 5, 11, 0), "imp_dummy_12345678")
        order1.updateShippingAddress("대구 수성구")
        order1.startDelivery("TRACK1234")
        order1.completeDelivery()
        orderRepository.save(order1)
    }
}
