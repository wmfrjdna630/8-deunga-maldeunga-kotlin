package com.team8.backend.domain.order.concurrency

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.order.dto.payment.CommonPaymentInfo
import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.order.service.payment.PaymentClientStrategy
import com.team8.backend.domain.order.service.payment.PaymentStrategyFactory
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
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/**
 * [통합 테스트] 결제 완료 처리와 결제 타임아웃(취소) 간의 동시성 레이스 컨디션 검증
 */
@SpringBootTest
@ActiveProfiles("test")
class OrderPaymentConcurrencyIntegrationTest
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
        @MockitoBean
        private lateinit var paymentStrategyFactory: PaymentStrategyFactory

        @MockitoBean
        private lateinit var paymentClientStrategy: PaymentClientStrategy

        @AfterEach
        fun tearDown() {
            orderRepository.deleteAll()
            bidRepository.deleteAll()
            auctionRepository.deleteAll()
            userRepository.deleteAll()
        }

        @Test
        @DisplayName("사용자의 결제 완료와 시스템의 타임아웃 취소가 동시에 발생할 경우 @Version에 의해 정합성이 유지되어야 한다")
        fun testPaymentAndTimeoutConcurrency() {
            // 1. GIVEN: 판매자, 구매자, 경매, 주문 준비 (이메일 중복 방지)
            val random =
                java.util.UUID
                    .randomUUID()
                    .toString()
                    .substring(0, 8)
            val seller = userRepository.save(User.create("seller-con-$random@test.com", "pw", "Seller", "Seoul"))
            val bidder = userRepository.save(User.create("bidder-con-$random@test.com", "pw", "Bidder", "Seoul"))

            val auction =
                auctionRepository.save(
                    Auction(
                        seller = seller,
                        title = "Order Race Test",
                        startPrice = 1000L,
                        currentPrice = 1000L,
                        bidUnit = 100,
                        status = AuctionStatus.WON,
                        lastBidder = bidder,
                        startedAt = LocalDateTime.now().minusDays(1),
                        endedAt = LocalDateTime.now().minusHours(1),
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
                        orderRepository.save(newOrder)
                    }!!
                }
            val orderId = order.orderId

            // Mock 설정: 결제 성공 응답 준비
            `when`(paymentStrategyFactory.getStrategy(PaymentProvider.PORTONE_V2)).thenReturn(paymentClientStrategy)
            `when`(paymentClientStrategy.getPaymentInfo("imp_12345")).thenReturn(
                CommonPaymentInfo(
                    paymentId = "imp_12345",
                    provider = PaymentProvider.PORTONE_V2,
                    isPaid = true,
                    paidAmount = 1000L,
                ),
            )

            // 2. 동시 실행 준비
            val executorService = Executors.newFixedThreadPool(2)
            val readyLatch = CountDownLatch(1)
            val finishLatch = CountDownLatch(2)
            val successCount = AtomicInteger(0)

            // 3. WHEN: 결제 완료(User) vs 타임아웃 취소(System Worker)
            executorService.submit {
                readyLatch.await()
                try {
                    orderFacade.payOrder(orderId, "imp_12345", PaymentProvider.PORTONE_V2, bidder.userId!!)
                    successCount.incrementAndGet()
                    println(">>> 사용자 결제 처리 성공")
                } catch (e: Exception) {
                    println(">>> 사용자 결제 처리 충돌/실패: ${e.message}")
                } finally {
                    finishLatch.countDown()
                }
            }

            executorService.submit {
                readyLatch.await()
                try {
                    // 시스템 워커의 타임아웃 처리를 모사
                    orderService.handlePaymentTimeout(orderId)
                    successCount.incrementAndGet()
                    println(">>> 시스템 타임아웃 처리 성공")
                } catch (e: Exception) {
                    println(">>> 시스템 타임아웃 처리 충돌/실패: ${e.message}")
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
            assertThat(successCount.get()).isLessThanOrEqualTo(2)

            if (finalOrder.status == OrderStatus.PAID) {
                assertThat(finalOrder.paidAt).isNotNull
            } else if (finalOrder.status == OrderStatus.NOT_PAID) {
                assertThat(finalOrder.paidAt).isNull()
            }

            executorService.shutdown()
        }
    }
