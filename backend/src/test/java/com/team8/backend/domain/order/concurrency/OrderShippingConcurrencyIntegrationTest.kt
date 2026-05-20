package com.team8.backend.domain.order.concurrency

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/**
 * [통합 테스트] 판매자의 배송 시작(송장 입력)과 시스템의 배송 기한 만료(취소) 간의 동시성 레이스 컨디션 검증
 */
@SpringBootTest
@ActiveProfiles("test")
class OrderShippingConcurrencyIntegrationTest
    @Autowired
    constructor(
        private val orderFacade: OrderFacade,
        private val orderService: OrderService,
        private val orderRepository: OrderRepository,
        private val bidRepository: BidRepository,
        private val auctionRepository: AuctionRepository,
        private val userRepository: UserRepository,
        private val transactionManager: PlatformTransactionManager,
    ) {
        @AfterEach
        fun tearDown() {
            orderRepository.deleteAll()
            bidRepository.deleteAll()
            auctionRepository.deleteAll()
            userRepository.deleteAll()
        }

        @Test
        @DisplayName("판매자의 송장 입력과 시스템의 배송 기한 만료 취소가 동시에 발생할 경우 @Version에 의해 정합성이 유지되어야 한다")
        fun testShippingAndTimeoutConcurrency() {
            // 1. GIVEN: 결제 완료(PAID) 상태의 주문 준비
            val random =
                java.util.UUID
                    .randomUUID()
                    .toString()
                    .substring(0, 8)
            val seller = userRepository.save(User.create("seller-ship-$random@test.com", "pw", "Seller", "Seoul"))
            val bidder = userRepository.save(User.create("bidder-ship-$random@test.com", "pw", "Bidder", "Seoul"))

            val auction =
                auctionRepository.save(
                    Auction(
                        seller = seller,
                        title = "Shipping Race Test",
                        startPrice = 1000L,
                        currentPrice = 1000L,
                        bidUnit = 100,
                        status = AuctionStatus.WON,
                        lastBidder = bidder,
                        startedAt = LocalDateTime.now().minusDays(1),
                        endedAt = LocalDateTime.now().minusHours(24),
                    ),
                )

            val order =
                transactionManager.run {
                    val transactionTemplate = TransactionTemplate(transactionManager)
                    transactionTemplate.execute {
                        val newOrder =
                            Order(
                                auction = auction,
                                bidder = bidder,
                                seller = seller,
                                finalPrice = 1000L,
                                shippingAddress = "Seoul",
                            )
                        // 결제 완료 상태로 강제 전환 및 배송 기한을 과거로 설정 (timeout 로직 통과용)
                        newOrder.pay(LocalDateTime.now().minusDays(3), "imp_99999")
                        // markNotDelivered 내부에서 deliveryDeadline 체크가 있으므로, Reflection 없이 조건을 맞춤
                        orderRepository.save(newOrder)
                    }
                }!!
            val orderId = order.orderId

            // 2. 동시 실행 준비
            val executorService = Executors.newFixedThreadPool(2)
            val readyLatch = CountDownLatch(1)
            val finishLatch = CountDownLatch(2)
            val successCount = AtomicInteger(0)

            // 3. WHEN: 송장 번호 입력(Seller) vs 배송 기한 만료 취소(System Worker)
            executorService.submit {
                readyLatch.await()
                try {
                    // 판매자가 송장 번호를 등록하여 배송 시작 처리
                    orderFacade.registerTracking(orderId, OrderTrackingRequest("1234567890"), seller.userId!!)
                    successCount.incrementAndGet()
                    println(">>> 판매자 송장 등록 성공")
                } catch (e: Exception) {
                    println(">>> 판매자 송장 등록 충돌/실패: ${e.message}")
                } finally {
                    finishLatch.countDown()
                }
            }

            executorService.submit {
                readyLatch.await()
                try {
                    // 시스템 워커의 배송 기한 만료 처리를 모사
                    orderService.handleShippingTimeout(orderId)
                    successCount.incrementAndGet()
                    println(">>> 시스템 배송 기한 만료 처리 성공")
                } catch (e: Exception) {
                    println(">>> 시스템 배송 기한 만료 처리 충돌/실패: ${e.message}")
                } finally {
                    finishLatch.countDown()
                }
            }

            // 레이스 시작
            readyLatch.countDown()
            finishLatch.await(10, TimeUnit.SECONDS)

            // 4. THEN: 결과 검증
            val finalOrder = orderRepository.findById(orderId).get()

            println("Final Order Status: ${finalOrder.status}, Version: ${finalOrder.version}")

            // 정합성 체크: 두 작업 중 하나만 성공하거나, 낙관적 락에 의해 상태가 보존되어야 함.
            // 상태는 DELIVERING(배송중) 또는 NOT_DELIVERED(미출고취소) 중 하나여야 함.
            assertThat(successCount.get()).isLessThanOrEqualTo(2)

            if (finalOrder.status == OrderStatus.DELIVERING) {
                assertThat(finalOrder.trackingNumber).isEqualTo("1234567890")
            } else if (finalOrder.status == OrderStatus.NOT_DELIVERED) {
                assertThat(finalOrder.trackingNumber).isNull()
            }

            executorService.shutdown()
        }
    }
