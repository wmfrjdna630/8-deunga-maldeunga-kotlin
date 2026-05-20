package com.team8.backend.domain.order.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.facade.OrderFacade
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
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
class OrderMyPageQueryIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var orderService: OrderService

    @Autowired
    private lateinit var orderFacade: OrderFacade

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var currentUser: User

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        currentUser = userRepository.save(User.create("order-current@test.com", "pw", "current", "Seoul"))
        val otherBuyer = userRepository.save(User.create("order-other-buyer@test.com", "pw", "otherBuyer", "Seoul"))
        val otherSeller = userRepository.save(User.create("order-other-seller@test.com", "pw", "otherSeller", "Seoul"))

        val base = LocalDateTime.of(2026, 1, 1, 12, 0)

        createOrder(currentUser, otherSeller, OrderStatus.AWAITING_PAYMENT, base.minusMinutes(1))
        createOrder(currentUser, otherSeller, OrderStatus.PAID, base.minusMinutes(2))
        createOrder(currentUser, otherSeller, OrderStatus.DELIVERING, base.minusMinutes(3))

        createOrder(otherBuyer, currentUser, OrderStatus.DELIVERED, base.minusMinutes(4))
        createOrder(otherBuyer, currentUser, OrderStatus.NOT_PAID, base.minusHours(50))
        createOrder(otherBuyer, currentUser, OrderStatus.NOT_DELIVERED, base.minusMinutes(6))

        createOrder(otherBuyer, otherSeller, OrderStatus.AWAITING_PAYMENT, base)
    }

    @Test
    @DisplayName("role BUYER returns only orders where current user is bidder")
    fun getMyOrders_BuyerRole() {
        // given 데이터에는 구매자/판매자/무관 주문이 섞여 있으므로 BUYER 조건만 분리되는지 검증합니다.
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                OrderHistoryRole.BUYER,
                null,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.content).allSatisfy { order ->
            assertThat(order.bidderId).isEqualTo(currentUser.userId!!)
        }
    }

    @Test
    @DisplayName("role SELLER returns only orders where current user is seller")
    fun getMyOrders_SellerRole() {
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                OrderHistoryRole.SELLER,
                null,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.content).allSatisfy { order ->
            assertThat(order.sellerId).isEqualTo(currentUser.userId!!)
        }
    }

    @Test
    @DisplayName("null role returns buyer or seller orders and excludes unrelated orders")
    fun getMyOrders_NullRole() {
        // role이 없으면 구매/판매 양쪽 참여 이력을 합쳐 조회하고, 무관한 주문은 제외해야 합니다.
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                null,
                null,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(6)
        assertThat(result.content).allSatisfy { order ->
            assertThat(order.bidderId == currentUser.userId!! || order.sellerId == currentUser.userId!!).isTrue()
        }
    }

    @Test
    @DisplayName("ONGOING filter returns only ongoing statuses")
    fun getMyOrders_OngoingFilter() {
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                null,
                OrderFilter.ONGOING,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.content)
            .extracting("status")
            .containsOnly(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING)
    }

    @Test
    @DisplayName("COMPLETED filter returns only completed statuses")
    fun getMyOrders_CompletedFilter() {
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                null,
                OrderFilter.COMPLETED,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.content)
            .extracting("status")
            .containsOnly(OrderStatus.DELIVERED, OrderStatus.NOT_PAID, OrderStatus.NOT_DELIVERED)
    }

    @Test
    @DisplayName("null filter does not apply status condition")
    fun getMyOrders_NullFilter() {
        val result: Page<OrderResponse> =
            orderFacade.getMyOrders(
                currentUser.userId!!,
                null,
                null,
                0,
                10,
            )

        assertThat(result.totalElements).isEqualTo(6)
    }

    @Test
    @DisplayName("page and size split results")
    fun getMyOrders_Paging() {
        // 같은 조건에서 page만 바꿨을 때 content는 나뉘고 totalElements/totalPages는 전체 기준을 유지해야 합니다.
        val firstPage = orderFacade.getMyOrders(currentUser.userId!!, null, null, 0, 2)
        val secondPage = orderFacade.getMyOrders(currentUser.userId!!, null, null, 1, 2)

        assertThat(firstPage.content).hasSize(2)
        assertThat(firstPage.totalElements).isEqualTo(6)
        assertThat(firstPage.totalPages).isEqualTo(3)
        assertThat(firstPage.hasNext()).isTrue()
        assertThat(secondPage.content).hasSize(2)
    }

    @Test
    @DisplayName("size over 100 is capped to 100")
    fun getMyOrders_SizeOverMax_IsCappedTo100() {
        val result = orderFacade.getMyOrders(currentUser.userId!!, null, null, 0, 101)

        assertThat(result.size).isEqualTo(100)
        assertThat(result.totalElements).isEqualTo(6)
    }

    @Test
    @DisplayName("negative page throws INVALID_REQUEST")
    fun getMyOrders_NegativePage_ThrowsInvalidRequest() {
        assertThatThrownBy { orderFacade.getMyOrders(currentUser.userId!!, null, null, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size less than 1 throws INVALID_REQUEST")
    fun getMyOrders_InvalidSize_ThrowsInvalidRequest() {
        assertThatThrownBy { orderFacade.getMyOrders(currentUser.userId!!, null, null, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    private fun createOrder(
        bidder: User,
        seller: User,
        status: OrderStatus,
        createdAt: LocalDateTime,
    ): Order {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "auction $status",
                    "/img.jpg",
                    "test auction",
                    1_000L,
                    1_000L,
                    null,
                    100,
                    AuctionStatus.WON,
                    createdAt.minusDays(1),
                    createdAt,
                    0L,
                    null,
                ),
            )

        val order =
            Order(
                auction = auction,
                bidder = bidder,
                seller = seller,
                finalPrice = 1_000L,
                shippingAddress = "Seoul",
                createdAt = createdAt,
            )

        applyStatus(order, status, createdAt)
        return orderRepository.save(order)
    }

    private fun applyStatus(
        order: Order,
        status: OrderStatus,
        createdAt: LocalDateTime,
    ) {
        when (status) {
            OrderStatus.AWAITING_PAYMENT -> {
            }

            OrderStatus.PAID -> {
                order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
            }

            OrderStatus.DELIVERING -> {
                order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
                order.startDelivery("TRACK-" + createdAt.minute)
            }

            OrderStatus.DELIVERED -> {
                order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
                order.startDelivery("TRACK-" + createdAt.minute)
                order.completeDelivery()
            }

            OrderStatus.NOT_PAID -> {
                order.markNotPaid()
            }

            OrderStatus.NOT_DELIVERED -> {
                order.pay(LocalDateTime.now().minusHours(73), UUID.randomUUID().toString())
                order.markNotDelivered()
            }
        }
    }
}
