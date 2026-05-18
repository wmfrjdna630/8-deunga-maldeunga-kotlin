package com.team8.backend.domain.order.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.payment.PaymentProvider // 추가된 import
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.DefaultTransactionDefinition

@SpringBootTest
@ActiveProfiles("test")
class OrderSchedulerConcurrencyTest {
    @Autowired
    private lateinit var orderScheduler: OrderScheduler

    @Autowired
    private lateinit var orderFacade: OrderFacade

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var tm: PlatformTransactionManager

    private var sellerId: Long = 0L
    private var bidderId: Long = 0L

    @BeforeEach
    fun setUp() {
        val deleteStatus = tm.getTransaction(DefaultTransactionDefinition())
        orderRepository.deleteAllInBatch()
        auctionRepository.deleteAllInBatch()
        userRepository.deleteAllInBatch()
        tm.commit(deleteStatus)

        val createStatus = tm.getTransaction(DefaultTransactionDefinition())
        val seller = userRepository.save(User.create("s_con@t.com", "p", "S", "서울"))
        val bidder = userRepository.save(User.create("b_con@t.com", "p", "B", "인천"))
        this.sellerId = seller.userId!!
        this.bidderId = bidder.userId!!
        tm.commit(createStatus)
    }

    @Test
    @DisplayName("결제 마감 스케줄러와 사용자의 결제가 동시에 발생하면 데이터 정합성이 유지된다")
    fun concurrency_Payment_Vs_Scheduler() {
        val status = tm.getTransaction(DefaultTransactionDefinition())
        val s = userRepository.findById(sellerId).orElseThrow()
        val b = userRepository.findById(bidderId).orElseThrow()

        val a =
            auctionRepository.save(
                Auction(
                    null,
                    s,
                    "경매1",
                    null,
                    null,
                    100L,
                    100L,
                    null,
                    10,
                    AuctionStatus.WON,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    0L,
                    null,
                ),
            )

        val o =
            orderRepository.save(
                Order(
                    auction = a,
                    bidder = b,
                    seller = s,
                    finalPrice = 10000L,
                    shippingAddress = "서울",
                    createdAt = LocalDateTime.now().minusHours(49),
                ),
            )
        tm.commit(status)

        val orderId = o.orderId
        val latch = CountDownLatch(2)

        Executors.newFixedThreadPool(2).use { executorService ->
            executorService.submit {
                try {
                    orderScheduler.handleOrderTimeouts()
                } catch (ignored: Exception) {
                } finally {
                    latch.countDown()
                }
            }
            executorService.submit {
                try {
                    orderFacade.payOrder(orderId, "imp_concurrency_test_123", PaymentProvider.PORTONE_V2, bidderId)
                } catch (ignored: Exception) {
                } finally {
                    latch.countDown()
                }
            }
            latch.await()
        }

        val result = orderRepository.findById(orderId).orElseThrow()

        // 💡 공통 메서드를 사용하여 하나로 묶어서 깔끔하게 출력
        if (result.status == OrderStatus.PAID) {
            printTestResult(
                "결제 vs 결제 기한 마감",
                "사용자 결제",
                "스케줄러 타임아웃",
                result.status.name,
                "결제 금액: ${result.finalPrice}원",
            )
        } else {
            printTestResult(
                "결제 vs 결제 기한 마감",
                "결제 기한 마감 스케줄러",
                "사용자 결제 요청",
                result.status.name,
                "결제 금액: ${result.finalPrice}원",
            )
        }

        assertThat(result.status).isIn(OrderStatus.NOT_PAID, OrderStatus.PAID)
    }

    @Test
    @DisplayName("발송 마감 스케줄러와 판매자의 발송이 동시에 발생하면 데이터 정합성이 유지된다")
    fun concurrency_Shipping_Vs_Scheduler() {
        val status = tm.getTransaction(DefaultTransactionDefinition())
        val s = userRepository.findById(sellerId).orElseThrow()
        val b = userRepository.findById(bidderId).orElseThrow()

        val a =
            auctionRepository.save(
                Auction(
                    null,
                    s,
                    "경매2",
                    null,
                    null,
                    100L,
                    100L,
                    null,
                    10,
                    AuctionStatus.WON,
                    LocalDateTime.now(),
                    LocalDateTime.now(),
                    0L,
                    null,
                ),
            )

        var o =
            Order(
                auction = a,
                bidder = b,
                seller = s,
                finalPrice = 1000L,
                shippingAddress = "주소",
                createdAt = LocalDateTime.now().minusHours(100),
            )

        o.pay(LocalDateTime.now().minusHours(73), "imp_shipping_concurrency_test")

        o = orderRepository.save(o)
        tm.commit(status)

        val orderId = o.orderId
        val latch = CountDownLatch(2)

        Executors.newFixedThreadPool(2).use { executorService ->
            executorService.submit {
                try {
                    orderScheduler.handleOrderTimeouts()
                } catch (ignored: Exception) {
                } finally {
                    latch.countDown()
                }
            }
            executorService.submit {
                try {
                    val request = OrderTrackingRequest("TRACK123")
                    orderFacade.registerTracking(orderId, request, sellerId)
                } catch (ignored: Exception) {
                } finally {
                    latch.countDown()
                }
            }
            latch.await()
        }

        val result = orderRepository.findById(orderId).orElseThrow()

        // 💡 공통 메서드를 사용하여 하나로 묶어서 깔끔하게 출력
        if (result.status == OrderStatus.DELIVERING) {
            printTestResult(
                "발송 vs 발송 기한 마감",
                "판매자 발송(운송장 등록)",
                "스케줄러 타임아웃",
                result.status.name,
                "📦 등록된 운송장: ${result.trackingNumber}",
            )
        } else {
            printTestResult("발송 vs 발송 기한 마감", "발송 기한 마감 스케줄러", "판매자 운송장 등록", result.status.name, "미발송 처리됨")
        }

        assertThat(result.status).isIn(OrderStatus.NOT_DELIVERED, OrderStatus.DELIVERING)
    }

    // =========================================================
    // 💡 중복된 프린트 로직을 하나로 묶은 공통 메서드
    // =========================================================
    private fun printTestResult(
        title: String,
        winner: String,
        loser: String,
        finalStatus: String,
        extraInfo: String?,
    ) {
        println("\n=================================================")
        println("========== [$title 경합 결과] ==========")
        println("=================================================")
        println("🏆 승자: $winner ($loser 요청 거절됨)")
        println("-------------------------------------------------")
        if (!extraInfo.isNullOrEmpty()) {
            println("📌 참고: $extraInfo")
        }
        println("✅ 주문 최종 상태: $finalStatus")
        println("=================================================\n")
    }
}
