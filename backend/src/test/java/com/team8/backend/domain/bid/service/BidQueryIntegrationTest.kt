package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.MyBidResponse
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BidQueryIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired private lateinit var bidService: BidService

    @Autowired private lateinit var bidRepository: BidRepository

    @Autowired private lateinit var auctionRepository: AuctionRepository

    @Autowired private lateinit var userRepository: UserRepository

    private lateinit var buyer: User
    private lateinit var otherBuyer: User
    private lateinit var auctionA: Auction
    private lateinit var auctionB: Auction
    private lateinit var auctionC: Auction
    private lateinit var otherAuction: Auction

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        val seller = userRepository.save(create("bid-query-seller@test.com", "pw", "seller", "Seoul"))
        buyer = userRepository.save(create("bid-query-buyer@test.com", "pw", "buyer", "Seoul"))
        otherBuyer = userRepository.save(create("bid-query-other-buyer@test.com", "pw", "otherBuyer", "Seoul"))

        auctionA = auctionRepository.save(createAuction(seller, "auction A", 1_000L))
        auctionB = auctionRepository.save(createAuction(seller, "auction B", 2_000L))
        auctionC = auctionRepository.save(createAuction(seller, "auction C", 3_000L))
        otherAuction = auctionRepository.save(createAuction(seller, "other auction", 4_000L))

        val base = LocalDateTime.of(2026, 1, 1, 12, 0)

        // 같은 경매에 여러 번 입찰한 경우, bids/me는 최신 입찰 1건만 보여준다.
        saveBid(auctionA, 1_100L, base)
        saveBid(auctionA, 1_200L, base.plusMinutes(1))
        saveBid(auctionA, 1_300L, base.plusMinutes(1))

        saveBid(auctionB, 2_100L, base.plusMinutes(2))
        saveBid(auctionB, 2_200L, base.plusMinutes(3))

        saveBid(auctionC, 3_100L, base.plusMinutes(4))

        // 다른 사용자의 입찰은 로그인 사용자 기준 조회 결과에서 제외되어야 한다.
        saveBid(otherBuyer, otherAuction, 4_100L, base.plusMinutes(5))
    }

    @Test
    @DisplayName("로그인 사용자 기준으로 경매별 최신 입찰 1건만 조회한다")
    fun 로그인_사용자_기준으로_경매별_최신_입찰_1건만_조회한다() {
        val auctionIdA = checkNotNull(auctionA.auctionId) { "auctionA ID 누락" }
        val auctionIdB = checkNotNull(auctionB.auctionId) { "auctionB ID 누락" }
        val auctionIdC = checkNotNull(auctionC.auctionId) { "auctionC ID 누락" }

        val result = bidService.getMyBids(buyer.userId!!, 0, 10)

        // 전체 Bid 로그는 7건이지만 /bids/me 정책상 경매별 최신 입찰 1건씩만 3건으로 조회되어야 합니다.
        assertThat(bidRepository.count()).isEqualTo(7)
        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.totalPages).isEqualTo(1)
        assertThat(result.content).hasSize(3)
        assertThat(result.content)
            .extracting<Long>(MyBidResponse::auctionId)
            .containsExactly(auctionIdC, auctionIdB, auctionIdA)
        assertThat(result.content)
            .extracting<Long>(MyBidResponse::myBidPrice)
            .containsExactly(3_100L, 2_200L, 1_300L)
    }

    @Test
    @DisplayName("다른 사용자의 입찰 내역은 조회되지 않는다")
    fun 다른_사용자의_입찰_내역은_조회되지_않는다() {
        val otherAuctionId = checkNotNull(otherAuction.auctionId) { "otherAuction ID 누락" }

        val result = bidService.getMyBids(buyer.userId!!, 0, 10)

        assertThat(result.content)
            .extracting<Long>(MyBidResponse::auctionId)
            .doesNotContain(otherAuctionId)
        assertThat(result.content)
            .extracting<Long>(MyBidResponse::myBidPrice)
            .doesNotContain(4_100L)
    }

    @Test
    @DisplayName("page=0 size=2이면 첫 페이지 2건과 total 정보를 반환한다")
    fun page_0_size_2이면_첫_페이지_2건과_total_정보를_반환한다() {
        val auctionIdB = checkNotNull(auctionB.auctionId) { "auctionB ID 누락" }
        val auctionIdC = checkNotNull(auctionC.auctionId) { "auctionC ID 누락" }

        val result = bidService.getMyBids(buyer.userId!!, 0, 2)

        // Page content는 2건으로 잘리지만 totalElements는 경매별 최신 입찰 3건 전체를 기준으로 계산됩니다.
        assertThat(result.content).hasSize(2)
        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.totalPages).isEqualTo(2)
        assertThat(result.content)
            .extracting<Long>(MyBidResponse::auctionId)
            .containsExactly(auctionIdC, auctionIdB)
    }

    @Test
    @DisplayName("page=1 size=2이면 두 번째 페이지 1건을 반환한다")
    fun page_1_size_2이면_두_번째_페이지_1건을_반환한다() {
        val auctionIdA = checkNotNull(auctionA.auctionId) { "auctionA ID 누락" }

        val result = bidService.getMyBids(buyer.userId!!, 1, 2)

        // 두 번째 페이지에는 최신 입찰 정렬상 남은 마지막 경매 1건만 담깁니다.
        assertThat(result.content).hasSize(1)
        assertThat(result.content.first().auctionId).isEqualTo(auctionIdA)
        assertThat(result.content.first().myBidPrice).isEqualTo(1_300L)
    }

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    fun page가_음수이면_invalid_request_예외가_발생한다() {
        assertThatThrownBy { bidService.getMyBids(buyer.userId!!, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { (it as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 1보다 작으면 INVALID_REQUEST 예외가 발생한다")
    fun size가_1보다_작으면_invalid_request_예외가_발생한다() {
        assertThatThrownBy { bidService.getMyBids(buyer.userId!!, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { (it as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 100보다 크면 100으로 제한한다")
    fun size가_100보다_크면_100으로_제한한다() {
        val result = bidService.getMyBids(buyer.userId!!, 0, 101)

        assertThat(result.size).isEqualTo(100)
        assertThat(result.totalElements).isEqualTo(3)
    }

    // ── 헬퍼 ──────────────────────────────────────────────────────────────────

    private fun saveBid(
        auction: Auction,
        bidPrice: Long,
        bidedAt: LocalDateTime,
    ): Bid = saveBid(buyer, auction, bidPrice, bidedAt)

    private fun saveBid(
        bidder: User,
        auction: Auction,
        bidPrice: Long,
        bidedAt: LocalDateTime,
    ): Bid = bidRepository.save(Bid(bidder, auction, bidPrice, bidedAt))

    private fun createAuction(
        seller: User,
        title: String,
        price: Long,
    ): Auction =
        Auction(
            null,
            seller,
            title,
            "/img.jpg",
            "test auction",
            price,
            price,
            null,
            100,
            AuctionStatus.ONGOING,
            LocalDateTime.now().minusDays(1),
            LocalDateTime.now().plusDays(1),
            0L,
            null,
        )
}
