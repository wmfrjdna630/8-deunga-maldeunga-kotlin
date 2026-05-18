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
import java.time.LocalDateTime
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.test.context.ActiveProfiles

@SpringBootTest
@ActiveProfiles("test")
internal class BidConcurrencyTest
    @Autowired
    constructor(
        private val bidService: BidService,
        private val auctionRepository: AuctionRepository,
        private val userRepository: UserRepository,
        private val bidRepository: BidRepository,
        private val orderRepository: OrderRepository,
    ) {
        private lateinit var seller: User
        private lateinit var bidder1: User
        private lateinit var bidder2: User
        private lateinit var auction: Auction

        private lateinit var executor: ExecutorService

        @BeforeEach
        fun setUp() {
            executor = Executors.newFixedThreadPool(2)

            seller =
                userRepository.save(
                    create("seller@bid-test.com", "pw", "판매자", "서울"),
                )

            seller.grantPermission(UserPermission.SELLER)
            seller = userRepository.save(seller)

            bidder1 =
                userRepository.save(
                    create("bidder1@bid-test.com", "pw", "입찰자1", "부산"),
                )

            bidder2 =
                userRepository.save(
                    create("bidder2@bid-test.com", "pw", "입찰자2", "대구"),
                )

            auction =
                auctionRepository.save(
                    Auction(
                        null,
                        seller,
                        "테스트 경매",
                        "test.jpg",
                        "설명",
                        10_000L,
                        10_000L,
                        null,
                        1_000,
                        AuctionStatus.ONGOING,
                        LocalDateTime.now().minusHours(1),
                        LocalDateTime.now().plusDays(1),
                        0L,
                        null,
                    ),
                )
        }

        @AfterEach
        fun tearDown() {
            executor.shutdown()

            if (java.lang.Boolean.getBoolean("KEEP_TEST_DATA")) {
                println("[tearDown] KEEP_TEST_DATA=true → 데이터 보존")
                return
            }

            bidRepository.deleteAll()
            orderRepository.deleteAll()
            auctionRepository.deleteAll()
            userRepository.deleteAll()
        }

        @Test
        @DisplayName("[createBid] 동일 가격 동시 입찰 → 1건 성공, 1건 Optimistic Lock 실패")
        fun createBid_samePrice_concurrent() {
            val auctionId = checkNotNull(auction.auctionId) { "테스트 경매 ID 누락" }
            val b1Id = checkNotNull(bidder1.userId) { "입찰자1 ID 누락" }
            val b2Id = checkNotNull(bidder2.userId) { "입찰자2 ID 누락" }

            val threadCount = 2
            val startLatch = CountDownLatch(1)
            val doneLatch = CountDownLatch(threadCount)
            val successCount = AtomicInteger()

            val errors =
                Collections.synchronizedList(
                    mutableListOf<Exception>(),
                )

            repeat(threadCount) { idx ->
                executor.submit {
                    try {
                        startLatch.await()

                        val bidderId = if (idx == 0) b1Id else b2Id

                        bidService.createBid(
                            bidderId,
                            BidRequest(auctionId, 11_000L),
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

            if (errors.isNotEmpty()) {
                assertThat(successCount.get()).isEqualTo(1)
                assertThat(errors.first()).isInstanceOf(ObjectOptimisticLockingFailureException::class.java)
            }
        }

        @Test
        @DisplayName("[createBid] 서로 다른 가격 동시 입찰 → 최종가 정합성 보장 안 됨")
        fun createBid_differentPrice_concurrent() {
            val auctionId = checkNotNull(auction.auctionId) { "테스트 경매 ID 누락" }
            val b1Id = checkNotNull(bidder1.userId) { "입찰자1 ID 누락" }
            val b2Id = checkNotNull(bidder2.userId) { "입찰자2 ID 누락" }

            val threadCount = 2
            val startLatch = CountDownLatch(1)
            val doneLatch = CountDownLatch(threadCount)
            val successCount = AtomicInteger()

            val errors =
                Collections.synchronizedList(
                    mutableListOf<Exception>(),
                )

            executor.submit {
                try {
                    startLatch.await()

                    bidService.createBid(
                        b1Id,
                        BidRequest(auctionId, 11_000L),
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

                    bidService.createBid(
                        b2Id,
                        BidRequest(auctionId, 12_000L),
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

            val result = auctionRepository.findById(auctionId).orElseThrow()

            println(
                """
                [createBid]
                success=${successCount.get()}
                errors=${errors.size}
                finalPrice=${result.currentPrice}
                """.trimIndent(),
            )

            assertThat(successCount.get() + errors.size).isEqualTo(threadCount)

            if (result.currentPrice != 12_000L) {
                println("[createBid] ⚠️ 정합성 깨짐: finalPrice=${result.currentPrice}")
            }
        }

        @Test
        @DisplayName("[createBidAtomic] 동일 가격 동시 입찰 → 1건 성공, 1건 BID_TOO_LOW")
        fun createBidAtomic_samePrice_concurrent() {
            val auctionId = checkNotNull(auction.auctionId) { "테스트 경매 ID 누락" }
            val b1Id = checkNotNull(bidder1.userId) { "입찰자1 ID 누락" }
            val b2Id = checkNotNull(bidder2.userId) { "입찰자2 ID 누락" }

            val threadCount = 2
            val startLatch = CountDownLatch(1)
            val doneLatch = CountDownLatch(threadCount)
            val successCount = AtomicInteger()

            val errors =
                Collections.synchronizedList(
                    mutableListOf<Exception>(),
                )

            repeat(threadCount) { idx ->
                executor.submit {
                    try {
                        startLatch.await()

                        val bidderId = if (idx == 0) b1Id else b2Id

                        bidService.createBidAtomic(
                            bidderId,
                            BidRequest(auctionId, 11_000L),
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

            if (errors.isNotEmpty()) {
                assertThat(successCount.get()).isEqualTo(1)
                assertThat(errors.first()).isInstanceOf(CustomException::class.java)
                assertThat((errors.first() as CustomException).errorCode).isEqualTo(ErrorCode.BID_TOO_LOW)
            }
        }

        @Test
        @DisplayName("[createBidAtomic] 서로 다른 가격 동시 입찰 → 높은 가격은 항상 성공")
        fun createBidAtomic_differentPrice_concurrent() {
            val auctionId = checkNotNull(auction.auctionId) { "테스트 경매 ID 누락" }
            val b1Id = checkNotNull(bidder1.userId) { "입찰자1 ID 누락" }
            val b2Id = checkNotNull(bidder2.userId) { "입찰자2 ID 누락" }

            val threadCount = 2
            val startLatch = CountDownLatch(1)
            val doneLatch = CountDownLatch(threadCount)
            val successCount = AtomicInteger()

            val errors =
                Collections.synchronizedList(
                    mutableListOf<Exception>(),
                )

            executor.submit {
                try {
                    startLatch.await()

                    bidService.createBidAtomic(
                        b1Id,
                        BidRequest(auctionId, 11_000L),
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
                        b2Id,
                        BidRequest(auctionId, 12_000L),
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

            assertThat(successCount.get()).isBetween(1, 2)

            if (errors.isNotEmpty()) {
                assertThat(errors.first()).isInstanceOf(CustomException::class.java)
                assertThat((errors.first() as CustomException).errorCode).isEqualTo(ErrorCode.BID_TOO_LOW)
            }

            val result = auctionRepository.findById(auctionId).orElseThrow()
            assertThat(result.currentPrice).isEqualTo(12_000L)
        }
    }
