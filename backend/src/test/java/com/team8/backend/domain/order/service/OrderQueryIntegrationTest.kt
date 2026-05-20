package com.team8.backend.domain.order.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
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
class OrderQueryIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var orderService: OrderService

    @Autowired
    private lateinit var orderFacade: OrderFacade

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    private lateinit var buyer: User
    private lateinit var seller: User

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()
        seller = userRepository.save(User.create("s_q@t.com", "p", "S", "J"))
        buyer = userRepository.save(User.create("b_q@t.com", "p", "B", "J"))

        // 진행중 2건, 완료 1건 생성
        createOrder(OrderStatus.AWAITING_PAYMENT, 0)
        createOrder(OrderStatus.PAID, 0)
        val failed = createOrder(OrderStatus.AWAITING_PAYMENT, 50)
        failed.markNotPaid()
        orderRepository.save(failed)
    }

    @Test
    @DisplayName("조회 필터링 테스트: 진행 중 2건, 완료 1건 확인")
    fun getMyOrders_Filter_Success() {
        // 기존 거래 이력 조회 테스트도 Page 반환 이후 동일한 filter 정책을 유지하는지 확인합니다.
        // 구매자 진행 중 내역
        val ongoing = orderFacade.getMyOrders(buyer.userId!!, OrderHistoryRole.BUYER, OrderFilter.ONGOING, 0, 10)
        assertThat(ongoing.content).hasSize(2)

        // 판매자 완료 내역
        val completed = orderFacade.getMyOrders(seller.userId!!, OrderHistoryRole.SELLER, OrderFilter.COMPLETED, 0, 10)
        assertThat(completed.content).hasSize(1)
        assertThat(completed.content[0].status).isEqualTo(OrderStatus.NOT_PAID)
    }

    private fun createOrder(
        status: OrderStatus,
        hoursAgo: Int,
    ): Order {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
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
        val order =
            Order(
                auction = auction,
                bidder = buyer,
                seller = seller,
                finalPrice = 1000L,
                shippingAddress = "Add",
                createdAt = LocalDateTime.now().minusHours(hoursAgo.toLong()),
            )
        if (status == OrderStatus.PAID) {
            order.pay(LocalDateTime.now(), "imp_query_test_uid")
        }
        return orderRepository.save(order)
    }
}
