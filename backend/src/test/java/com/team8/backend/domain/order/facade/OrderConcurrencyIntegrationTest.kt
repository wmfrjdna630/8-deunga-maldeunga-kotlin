package com.team8.backend.domain.order.facade

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean

@SpringBootTest
@ActiveProfiles("test")
class OrderConcurrencyIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var orderFacade: OrderFacade

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @MockitoBean
    private lateinit var portOneService: PortOneService

    private var orderId: Long = 0L
    private var userId: Long = 0L

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        val s = userRepository.save(User.create("s_c@t.com", "p", "S", "A"))
        val b = userRepository.save(User.create("b_c@t.com", "p", "B", "A"))
        userId = b.userId!!

        // currentPrice 및 필수 시간/상태 필드 추가
        val a =
            auctionRepository.save(
                Auction(
                    null,
                    s,
                    "T",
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
                    finalPrice = 1000L,
                    shippingAddress = "A",
                    createdAt = LocalDateTime.now(),
                ),
            )
        orderId = o.orderId
    }

    @Test
    @DisplayName("동시에 10번 결제 요청 시 1번만 성공한다")
    fun concurrentPayment() {
        // PortOne Mock Setup
        given(portOneService.accessToken).willReturn("mock-token")
        given(
            portOneService.getPaymentInfo("payment_id_test", "mock-token"),
        ).willReturn(
            mapOf(
                "transactions" to
                    listOf(
                        mapOf(
                            "is_primary" to true,
                            "status" to "PAID",
                            "amount" to mapOf("total" to 1000),
                        ),
                    ),
            ),
        )

        val threads = 10
        val es = Executors.newFixedThreadPool(threads)
        val latch = CountDownLatch(threads)
        val success = AtomicInteger()

        repeat(threads) {
            es.execute {
                try {
                    orderFacade.payOrder(orderId, "payment_id_test", PaymentProvider.PORTONE_V2, userId)
                    success.incrementAndGet()
                } catch (ignored: Exception) {
                    // 동시성 충돌 시 발생하는 OptimisticLockingFailureException 등이 여기서 잡힙니다
                } finally {
                    latch.countDown()
                }
            }
        }
        latch.await()
        es.shutdown()

        // @Version 덕분에 여러 요청 중 하나만 성공해야 합니다
        assertThat(success.get()).isEqualTo(1)
    }
}
