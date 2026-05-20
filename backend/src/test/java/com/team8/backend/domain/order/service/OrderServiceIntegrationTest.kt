package com.team8.backend.domain.order.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.User.Companion.create
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.Page
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderServiceIntegrationTest {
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

    private lateinit var seller: User
    private lateinit var bidder: User
    private lateinit var auction: Auction

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        seller = userRepository.save(create("s1@t.com", "pw", "판매자", "주소"))
        bidder = userRepository.save(create("b1@t.com", "pw", "낙찰자", "주소"))

        // Auction.builder() 대신 자바 엔티티의 전체 생성자를 직접 사용하도록 변경합니다.
        auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "상품",
                    null,
                    null,
                    1000L,
                    10000L,
                    bidder,
                    100,
                    AuctionStatus.WON,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now(),
                    0L,
                    null,
                ),
            )
    }

    @Test
    @DisplayName("주문 생성 및 배송지 수정이 정상 동작한다")
    fun createAndUpdateOrder() {
        orderService.createOrder(auction, bidder, 10000L)
        val order = orderRepository.findAll()[0]
        assertThat(order.status).isEqualTo(OrderStatus.AWAITING_PAYMENT)

        orderService.updateAddress(order, "변경 주소")
        assertThat(order.shippingAddress).isEqualTo("변경 주소")
    }

    @Test
    @DisplayName("결제부터 배송 시작까지 전체 흐름을 검증한다")
    fun fullOrderFlow() {
        // 1. 주문 생성
        orderService.createOrder(auction, bidder, 10000L)
        val order = orderRepository.findAll()[0]

        orderService.processPayment(order, "imp_test_full_flow")
        assertThat(order.status).isEqualTo(OrderStatus.PAID)
        assertThat(order.paymentId).isEqualTo("imp_test_full_flow") // 저장 여부까지 검증하면 더 좋습니다.

        // 2. 배송 처리
        orderService.processShipping(order, "TRK123")
        assertThat(order.status).isEqualTo(OrderStatus.DELIVERING)
        assertThat(order.trackingNumber).isEqualTo("TRK123")
    }

    @Test
    @DisplayName("필터(진행중/완료)에 따른 내 거래 내역 조회가 정상 동작한다")
    fun getMyOrders_WithFilters() {
        // 주문 생성/상태 변경 흐름 뒤에도 마이페이지 filter 조회 정책이 깨지지 않는지 확인합니다.
        orderService.createOrder(auction, bidder, 10000L)

        val ongoingOrders: Page<OrderResponse> =
            orderFacade.getMyOrders(bidder.userId!!, OrderHistoryRole.BUYER, OrderFilter.ONGOING, 0, 10)
        assertThat(ongoingOrders.content).hasSize(1)

        val completedOrders: Page<OrderResponse> =
            orderFacade.getMyOrders(bidder.userId!!, OrderHistoryRole.BUYER, OrderFilter.COMPLETED, 0, 10)
        assertThat(completedOrders.content).isEmpty()
    }
}
