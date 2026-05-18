package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import java.time.LocalDateTime
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@SpringBootTest
@ActiveProfiles("test")
internal class BidConcurrencyTest @Autowired constructor(
    private val bidService: BidService,
    private val auctionRepository: AuctionRepository,
    private val userRepository: UserRepository,
    private val bidRepository: BidRepository,
    private val orderRepository: OrderRepository
) {

    private lateinit var seller: User
    private lateinit var bidder1: User
    private lateinit var bidder2: User
    private lateinit var auction: Auction

    private lateinit var executor: ExecutorService

    @BeforeEach
    fun setUp() {
        executor = Executors.newFixedThreadPool(2)

        seller = userRepository.save(
            create(
                "seller@bid-test.com",
                "pw",
                "판매자",
                "서울"
            )
        )

        seller.grantPermission(UserPermission.SELLER)
        seller = userRepository.save(seller)

        bidder1 = userRepository.save(
            create(
                "bidder1@bid-test.com",
                "pw",
                "입찰자1",
                "부산"
            )
        )

        bidder2 = userRepository.save(
            create(
                "bidder2@bid-test.com",
                "pw",
                "입찰자2",
                "대구"
            )
        )

        auction = auctionRepository.save(
            Auction.builder()
                .seller(seller)
                .title("테스트 경매")
                .description("설명")
                .imageUrl("test.jpg")
                .startPrice(10000L)
                .currentPrice(10000L)
                .bidUnit(1000)
                .status(AuctionStatus.ONGOING)
                .startedAt(LocalDateTime.now().minusHours(1))
                .endedAt(LocalDateTime.now().plusDays(1))
                .build()
        )
    }

    @AfterEach
    fun tearDown() {
        executor.shutdown()
        executor.awaitTermination(5, TimeUnit.SECONDS)

        // 테스트 데이터 유지 옵션
        // ./gradlew test --tests "*.BidConcurrencyTest" -DKEEP_TEST_DATA=true
        if (java.lang.Boolean.getBoolean("KEEP_TEST_DATA")) {
            println("[tearDown] KEEP_TEST_DATA=true → 데이터 보존")
            return
        }

        bidRepository.deleteAll()
        orderRepository.deleteAll()
        auctionRepository.deleteAll()
        userRepository.deleteAll()
    }

//    @Test
//    @DisplayName("[createBid] 동일 가격 동시 입찰 → 1건 성공, 1건 Optimistic Lock 실패")
//    fun createBid_samePrice_concurrent() {
//
//        val startLatch = CountDownLatch(1)
//        val doneLatch = CountDownLatch(2)
//
//        val successCount = AtomicInteger(0)
//
//        val errors = Collections.synchronizedList(
//            mutableListOf<Exception>()
//        )
//
//        repeat(2) { idx ->
//
//            executor.submit {
//
//                try {
//                    startLatch.await()
//
//                    val bidderId =
//                        if (idx == 0) bidder1.userId!!
//                        else bidder2.userId!!
//
//                    bidService.createBid(
//                        bidderId,
//                        BidRequest(
//                            auction.getAuctionId(),
//                            11000L
//                        )
//                    )
//
//                    successCount.incrementAndGet()
//
//                } catch (e: Exception) {
//                    errors.add(e)
//                } finally {
//                    doneLatch.countDown()
//                }
//            }
//        }
//
//        startLatch.countDown()
//        doneLatch.await(10, TimeUnit.SECONDS)
//
//        assertThat(successCount.get()).isEqualTo(1)
//        assertThat(errors).hasSize(1)
//
//        assertThat(errors.first())
//            .isInstanceOf(ObjectOptimisticLockingFailureException::class.java)
//    }
//
//    @Test
//    @DisplayName("[createBid] 서로 다른 가격 동시 입찰 → 정합성 깨질 수 있음")
//    fun createBid_differentPrice_concurrent() {
//
//        val startLatch = CountDownLatch(1)
//        val doneLatch = CountDownLatch(2)
//
//        val successCount = AtomicInteger(0)
//
//        val errors = Collections.synchronizedList(
//            mutableListOf<Exception>()
//        )
//
//        executor.submit {
//
//            try {
//                startLatch.await()
//
//                bidService.createBid(
//                    bidder1.userId!!,
//                    BidRequest(
//                        auction.getAuctionId(),
//                        11000L
//                    )
//                )
//
//                successCount.incrementAndGet()
//
//            } catch (e: Exception) {
//                errors.add(e)
//            } finally {
//                doneLatch.countDown()
//            }
//        }
//
//        executor.submit {
//
//            try {
//                startLatch.await()
//
//                bidService.createBid(
//                    bidder2.userId!!,
//                    BidRequest(
//                        auction.getAuctionId(),
//                        12000L
//                    )
//                )
//
//                successCount.incrementAndGet()
//
//            } catch (e: Exception) {
//                errors.add(e)
//            } finally {
//                doneLatch.countDown()
//            }
//        }
//
//        startLatch.countDown()
//        doneLatch.await(10, TimeUnit.SECONDS)
//
//        val result = auctionRepository.findById(
//            auction.auctionId
//        ).orElseThrow()
//
//        println(
//            """
//            [createBid]
//            success=${successCount.get()}
//            errors=${errors.size}
//            finalPrice=${result.currentPrice}
//            """.trimIndent()
//        )
//
//        assertThat(successCount.get() + errors.size)
//            .isEqualTo(2)
//
//        // 현재 createBid 방식은 정합성이 깨질 수 있음
//        // 따라서 11000 or 12000 모두 가능
//        assertThat(result.currentPrice)
//            .isIn(11000L, 12000L)
//    }

    @Test
    @DisplayName("[createBidAtomic] 동일 가격 동시 입찰 → 1건 성공, 1건 BID_TOO_LOW")
    fun createBidAtomic_samePrice_concurrent() {

        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)

        val successCount = AtomicInteger(0)

        val errors = Collections.synchronizedList(
            mutableListOf<Exception>()
        )

        repeat(2) { idx ->

            executor.submit {

                try {
                    startLatch.await()

                    val bidderId =
                        if (idx == 0) bidder1.userId!!
                        else bidder2.userId!!

                    bidService.createBidAtomic(
                        bidderId,
                        BidRequest(
                            auction.getAuctionId(),
                            11000L
                        )
                    )

                    successCount.incrementAndGet()

                } catch (e: Exception) {
                    errors.add(e)
                } finally {
                    doneLatch.countDown()
                }
            }
        }

        startLatch.countDown()
        doneLatch.await(10, TimeUnit.SECONDS)

        assertThat(successCount.get()).isEqualTo(1)
        assertThat(errors).hasSize(1)

        val exception = errors.first() as CustomException

        assertThat(exception.errorCode)
            .isEqualTo(ErrorCode.BID_TOO_LOW)
    }

    @Test
    @DisplayName("[createBidAtomic] 서로 다른 가격 동시 입찰 → 최종가 12000 보장")
    fun createBidAtomic_differentPrice_concurrent() {

        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(2)

        val successCount = AtomicInteger(0)

        val errors = Collections.synchronizedList(
            mutableListOf<Exception>()
        )

        executor.submit {

            try {
                startLatch.await()

                bidService.createBidAtomic(
                    bidder1.userId!!,
                    BidRequest(
                        auction.auctionId,
                        11000L
                    )
                )

                successCount.incrementAndGet()

            } catch (e: Exception) {
                errors.add(e)
            } finally {
                doneLatch.countDown()
            }
        }

        executor.submit {

            try {
                startLatch.await()

                bidService.createBidAtomic(
                    bidder2.userId!!,
                    BidRequest(
                        auction.getAuctionId(),
                        12000L
                    )
                )

                successCount.incrementAndGet()

            } catch (e: Exception) {
                errors.add(e)
            } finally {
                doneLatch.countDown()
            }
        }

        startLatch.countDown()
        doneLatch.await(10, TimeUnit.SECONDS)

        assertThat(successCount.get())
            .isBetween(1, 2)

        if (errors.isNotEmpty()) {

            val exception = errors.first() as CustomException

            assertThat(exception.errorCode)
                .isEqualTo(ErrorCode.BID_TOO_LOW)
        }

        val result = auctionRepository.findById(
            auction.auctionId
        ).orElseThrow()

        // 원자적 UPDATE 방식은 항상 높은 가격 보장
        assertThat(result.currentPrice)
            .isEqualTo(12000L)
    }
}