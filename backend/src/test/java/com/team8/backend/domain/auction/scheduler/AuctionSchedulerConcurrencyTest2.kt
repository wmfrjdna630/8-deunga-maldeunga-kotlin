package com.team8.backend.domain.auction.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.facade.AuctionFacadeImpl
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.AuctionService
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.bid.service.BidService
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("test")
internal class AuctionSchedulerConcurrencyTest2 {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var auctionService: AuctionService

    @Autowired
    private lateinit var bidService: BidService

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var bidRepository: BidRepository

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var auctionFacade: AuctionFacadeImpl

    private lateinit var seller: User
    private lateinit var bidder: User

    @BeforeEach
    fun setUp() {
        seller = userRepository.save(create("seller@scheduler-test.com", "pw", "판매자", "서울"))
        seller.grantPermission(UserPermission.SELLER)
        userRepository.save(seller)

        bidder = userRepository.save(create("bidder@scheduler-test.com", "pw", "입찰자", "부산"))
    }

    @AfterEach
    fun tearDown() {
        databaseCleaner.clean()
    }

    @Test
    @DisplayName("[버그] 입찰로 5분 연장된 경매에 closeAuction이 동시에 실행되면 불필요한 충돌이 발생한다")
    @Throws(InterruptedException::class)
    fun auctionShouldBeOngoingWhenCloseAuctionAndBidConcurrently() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "연장 테스트 경매",
                    "test.jpg",
                    "설명",
                    10000L,
                    10000L,
                    null,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusHours(1),
                    LocalDateTime.now().plusMinutes(3),
                    0L,
                    null,
                ),
            )

        val auctionId = checkNotNull(auction.auctionId) { "테스트용 경매 ID 생성 실패" }
        val bidderId = checkNotNull(bidder.userId) { "테스트용 입찰자 ID 누락" }

        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)
        val exceptionCount = AtomicInteger(0)

        val executor = Executors.newFixedThreadPool(2)

        // Thread A: 입찰 → extendAuctionIfNeeded → endedAt 연장, version 증가
        executor.submit {
            try {
                startLatch.await()
                bidService.createBid(
                    bidderId,
                    BidRequest(auctionId, 11000L),
                )
            } catch (_: Exception) {
                exceptionCount.incrementAndGet()
            } finally {
                doneLatch.countDown()
            }
        }

        // Thread B: 스케줄러 closeAuction 시뮬레이션
        executor.submit {
            try {
                startLatch.await()
                auctionFacade.closeAuction(auctionId)
            } catch (_: Exception) {
                exceptionCount.incrementAndGet()
            } finally {
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        doneLatch.await(10, TimeUnit.SECONDS)
        executor.shutdown()

        // 경매는 입찰로 endedAt이 연장되었으므로 ONGOING이어야 한다
        val result = auctionRepository.findById(auctionId).orElseThrow()
        Assertions
            .assertThat(result.status)
            .`as`("5분 연장된 경매는 closeAuction 후에도 ONGOING이어야 합니다.")
            .isEqualTo(AuctionStatus.ONGOING)

        Assertions
            .assertThat(exceptionCount.get())
            .`as`("closeAuction은 OptimisticLock 충돌을 내부에서 처리해야 합니다.")
            .isZero()
    }

    @Test
    @DisplayName("[정상] closeAuction 동시 호출 시 주문은 하나만 생성되어야 한다")
    @Throws(InterruptedException::class)
    fun orderShouldBeCreatedOnlyOnceWhenCloseAuctionCalledConcurrently() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "낙찰 경매",
                    "test.jpg",
                    "설명",
                    10000L,
                    50000L,
                    bidder,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusDays(2),
                    LocalDateTime.now().minusMinutes(1),
                    0L,
                    null,
                ),
            )

        val auctionId = checkNotNull(auction.auctionId) { "테스트용 경매 ID 생성 실패" }

        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)

        val executor = Executors.newFixedThreadPool(2)

        val closeTask =
            Runnable {
                try {
                    startLatch.await()
                    auctionFacade.closeAuction(auctionId)
                } catch (_: Exception) {
                    // OptimisticLock 충돌은 스케줄러가 처리 (retry)
                } finally {
                    doneLatch.countDown()
                }
            }

        executor.submit(closeTask)
        executor.submit(closeTask)

        startLatch.countDown()
        doneLatch.await(10, TimeUnit.SECONDS)
        executor.shutdown()

        val orderCount = orderRepository.count()
        Assertions
            .assertThat(orderCount)
            .`as`("closeAuction이 두 번 호출되어도 주문은 정확히 하나만 생성되어야 합니다.")
            .isEqualTo(1L)

        val result = auctionRepository.findById(auctionId).orElseThrow()
        Assertions
            .assertThat(result.status)
            .`as`("낙찰자가 있는 경매는 WON 상태가 되어야 합니다.")
            .isEqualTo(AuctionStatus.WON)
    }

    @Test
    @DisplayName("[정상] 입찰자 없는 경매는 closeAuction 시 UNSOLD가 되고 주문이 생성되지 않아야 한다")
    fun auctionShouldBeUnsoldWhenNoBidderExists() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "유찰 경매",
                    "test.jpg",
                    "설명",
                    10000L,
                    10000L,
                    null,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusDays(2),
                    LocalDateTime.now().minusMinutes(1),
                    0L,
                    null,
                ),
            )

        val auctionId = checkNotNull(auction.auctionId) { "테스트용 경매 ID 생성 실패" }

        auctionFacade.closeAuction(auctionId)

        val result = auctionRepository.findById(auctionId).orElseThrow()
        Assertions.assertThat(result.status).isEqualTo(AuctionStatus.UNSOLD)
        Assertions.assertThat(orderRepository.count()).isZero()
    }

    @Test
    @DisplayName("[정상] 이미 WON 상태인 경매에 closeAuction 재호출 시 상태가 바뀌지 않아야 한다")
    fun auctionStatusShouldNotChangeWhenCloseAuctionReCalled() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "낙찰된 경매",
                    "test.jpg",
                    "설명",
                    10000L,
                    50000L,
                    bidder,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now().minusDays(2),
                    LocalDateTime.now().minusMinutes(1),
                    0L,
                    null,
                ),
            )

        val auctionId = checkNotNull(auction.auctionId) { "테스트용 경매 ID 생성 실패" }

        // 1차 closeAuction → WON + 주문 생성
        auctionFacade.closeAuction(auctionId)
        Assertions.assertThat(orderRepository.count()).isEqualTo(1L)

        // 2차 closeAuction → status != ONGOING → 조기 리턴, 주문 추가 생성 없음
        auctionFacade.closeAuction(auctionId)

        Assertions
            .assertThat(orderRepository.count())
            .`as`("이미 종료된 경매에 closeAuction 재호출 시 추가 주문이 생성되어서는 안 됩니다.")
            .isEqualTo(1L)

        val result = auctionRepository.findById(auctionId).orElseThrow()
        Assertions.assertThat(result.status).isEqualTo(AuctionStatus.WON)
    }
}
