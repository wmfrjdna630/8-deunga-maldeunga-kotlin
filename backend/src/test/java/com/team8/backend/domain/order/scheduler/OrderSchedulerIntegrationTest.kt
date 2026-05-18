package com.team8.backend.domain.order.scheduler

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import jakarta.persistence.EntityManager
import java.time.LocalDateTime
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
internal class OrderSchedulerIntegrationTest {
    @Autowired
    private lateinit var orderScheduler: OrderScheduler

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var tm: PlatformTransactionManager

    @Autowired
    private lateinit var em: EntityManager

    private lateinit var seller: User
    private lateinit var bidder: User

    @BeforeEach
    fun setUp() {
        val deleteStatus = tm.getTransaction(DefaultTransactionDefinition())
        orderRepository.deleteAllInBatch()
        auctionRepository.deleteAllInBatch()
        userRepository.deleteAllInBatch()
        tm.commit(deleteStatus)

        // 2. 기본 사용자 데이터 생성 및 물리 커밋
        val createStatus = tm.getTransaction(DefaultTransactionDefinition())
        seller = userRepository.save(User.create("seller@test.com", "pw", "판매자", "주소"))
        bidder = userRepository.save(User.create("bidder@test.com", "pw", "구매자", "주소"))
        tm.commit(createStatus)
    }

    @Test
    @DisplayName("결제 및 출고 기한이 만료된 주문들이 스케줄러에 의해 일괄 처리된다")
    fun handleOrderTimeouts_Success() {
        // Given: 테스트용 데이터 생성
        val status = tm.getTransaction(DefaultTransactionDefinition())

        // (1) 결제 기한 만료 케이스: 49시간 전 생성된 주문
        val a1 = createAuction("상품1")
        val o1 =
            orderRepository.save(
                Order(
                    auction = a1,
                    bidder = bidder,
                    seller = seller,
                    finalPrice = 1000L,
                    shippingAddress = "서울",
                    createdAt = LocalDateTime.now().minusHours(49),
                ),
            )

        // (2) 출고 기한 만료 케이스: 73시간 전 결제 완료된 주문
        val a2 = createAuction("상품2")
        var o2 =
            Order(
                auction = a2,
                bidder = bidder,
                seller = seller,
                finalPrice = 1000L,
                shippingAddress = "서울",
                createdAt = LocalDateTime.now().minusHours(100),
            )
        o2.pay(LocalDateTime.now().minusHours(73), "imp_timeout_test_73")
        o2 = orderRepository.save(o2)

        // (3) 정상 주문 케이스: 현재 시점에 생성된 주문
        val a3 = createAuction("상품3")
        val o3 =
            orderRepository.save(
                Order(
                    auction = a3,
                    bidder = bidder,
                    seller = seller,
                    finalPrice = 1000L,
                    shippingAddress = "서울",
                    createdAt = LocalDateTime.now(),
                ),
            )

        tm.commit(status)

        // When: 스케줄러 실행
        orderScheduler.handleOrderTimeouts()
        em.clear()

        // Then: 각 주문의 상태 변화 검증
        val result1 = orderRepository.findById(o1.orderId).orElseThrow()
        val result2 = orderRepository.findById(o2.orderId).orElseThrow()
        val result3 = orderRepository.findById(o3.orderId).orElseThrow()

        assertThat(result1.status).isEqualTo(OrderStatus.NOT_PAID) // 48시간 초과 -> 미결제 처리
        assertThat(result2.status).isEqualTo(OrderStatus.NOT_DELIVERED) // 72시간 초과 -> 미출고 처리
        assertThat(result3.status).isEqualTo(OrderStatus.AWAITING_PAYMENT) // 기한 내 -> 상태 유지
    }

    private fun createAuction(title: String): Auction =
        auctionRepository.save(
            Auction(
                null,
                seller,
                title,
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
}
