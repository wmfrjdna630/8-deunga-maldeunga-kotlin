package com.team8.backend.domain.order.controller

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import java.util.UUID
import org.hamcrest.Matchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderMyPageControllerTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var userDetails: CustomUserDetails
    private lateinit var currentUser: User

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        currentUser = userRepository.save(User.create("order-controller-current@test.com", "pw", "current", "Seoul"))
        val otherBuyer =
            userRepository.save(
                User.create("order-controller-other-buyer@test.com", "pw", "otherBuyer", "Seoul"),
            )
        val otherSeller =
            userRepository.save(
                User.create("order-controller-other-seller@test.com", "pw", "otherSeller", "Seoul"),
            )
        userDetails =
            CustomUserDetails(
                currentUser.userId!!,
                currentUser.email,
                UserRole.ROLE_USER,
                currentUser.nickname,
            )

        val base = LocalDateTime.of(2026, 1, 1, 12, 0)

        // 로그인 사용자가 구매자인 진행 중 주문 3건
        createOrder(currentUser, otherSeller, OrderStatus.AWAITING_PAYMENT, base.minusMinutes(1))
        createOrder(currentUser, otherSeller, OrderStatus.PAID, base.minusMinutes(2))
        createOrder(currentUser, otherSeller, OrderStatus.DELIVERING, base.minusMinutes(3))

        // 로그인 사용자가 판매자인 완료/종료 주문 2건
        createOrder(otherBuyer, currentUser, OrderStatus.DELIVERED, base.minusMinutes(4))
        createOrder(otherBuyer, currentUser, OrderStatus.NOT_PAID, base.minusHours(60))

        // 조회 결과에서 제외되어야 하는 무관한 주문
        createOrder(otherBuyer, otherSeller, OrderStatus.AWAITING_PAYMENT, base.minusMinutes(5))
    }

    @Test
    @DisplayName("GET /api/orders/me role=BUYER이면 구매 주문을 PageResponse로 반환한다")
    fun `role BUYER이면 구매 주문을 page response로 반환한다`() {
        // role=BUYER일 때는 로그인 사용자가 bidder인 주문만 PageResponse.content에 담기는지 검증합니다.
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("role", "BUYER")
                    .param("page", "0")
                    .param("size", "2")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(2)))
            .andExpect(jsonPath("$.result.page", `is`(0)))
            .andExpect(jsonPath("$.result.size", `is`(2)))
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.totalPages", `is`(2)))
            .andExpect(jsonPath("$.result.hasNext", `is`(true)))
            .andExpect(jsonPath("$.result.content[0].bidderId", `is`(currentUser.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[1].bidderId", `is`(currentUser.userId!!.toInt())))
    }

    @Test
    @DisplayName("GET /api/orders/me role=SELLER이면 판매 주문만 반환한다")
    fun `role SELLER이면 판매 주문만 반환한다`() {
        // role=SELLER일 때는 같은 사용자라도 seller 기준 거래만 조회해야 합니다.
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("role", "SELLER")
                    .param("page", "0")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(2)))
            .andExpect(jsonPath("$.result.totalElements", `is`(2)))
            .andExpect(jsonPath("$.result.content[0].sellerId", `is`(currentUser.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[1].sellerId", `is`(currentUser.userId!!.toInt())))
    }

    @Test
    @DisplayName("GET /api/orders/me filter=ONGOING이면 진행 중 주문만 반환한다")
    fun `filter ONGOING이면 진행중 주문만 반환한다`() {
        // ONGOING 필터가 AWAITING_PAYMENT/PAID/DELIVERING 상태 집합으로 변환되는지 확인합니다.
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("filter", "ONGOING")
                    .param("page", "0")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(3)))
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.content[0].status", `is`("AWAITING_PAYMENT")))
            .andExpect(jsonPath("$.result.content[1].status", `is`("PAID")))
            .andExpect(jsonPath("$.result.content[2].status", `is`("DELIVERING")))
    }

    @Test
    @DisplayName("GET /api/orders/me filter=COMPLETED이면 완료/종료 주문만 반환한다")
    fun `filter COMPLETED이면 완료 종료 주문만 반환한다`() {
        // COMPLETED 필터는 완료/기한 만료 상태만 남겨 마이페이지 완료 탭 기준을 맞춥니다.
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("filter", "COMPLETED")
                    .param("page", "0")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(2)))
            .andExpect(jsonPath("$.result.totalElements", `is`(2)))
            .andExpect(jsonPath("$.result.content[0].status", `is`("DELIVERED")))
            .andExpect(jsonPath("$.result.content[1].status", `is`("NOT_PAID")))
    }

    @Test
    @DisplayName("GET /api/orders/me page가 음수이면 400 응답을 반환한다")
    fun `page가 음수이면 400을 반환한다`() {
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("page", "-1")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code", `is`("400-1")))
    }

    @Test
    @DisplayName("GET /api/orders/me 잘못된 role 값이면 400 응답을 반환한다")
    fun `잘못된 role 값이면 400을 반환한다`() {
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("role", "INVALID")
                    .param("page", "0")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(userDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code", `is`("400-1")))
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
                    "order controller auction",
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
            OrderStatus.PAID -> order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
            OrderStatus.DELIVERING -> {
                order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
                order.startDelivery("TRACK-" + createdAt.minute)
            }
            OrderStatus.DELIVERED -> {
                order.pay(createdAt.plusMinutes(1), UUID.randomUUID().toString())
                order.startDelivery("TRACK-" + createdAt.minute)
                order.completeDelivery()
            }
            OrderStatus.NOT_PAID -> order.markNotPaid()
            OrderStatus.NOT_DELIVERED -> {
                order.pay(LocalDateTime.now().minusHours(73), UUID.randomUUID().toString())
                order.markNotDelivered()
            }
        }
    }
}
