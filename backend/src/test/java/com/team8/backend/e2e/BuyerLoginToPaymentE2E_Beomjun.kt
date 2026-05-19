package com.team8.backend.e2e

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.dto.request.PaymentRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import jakarta.persistence.EntityManager
import java.time.LocalDateTime
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

// 로그인 -> 내 거래 내역 조회 -> 주문 상세 조회 -> 배송지 입력 -> 결제 -> PAID 변경 확인
@Suppress("ktlint:standard:class-naming")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BuyerLoginToPaymentE2E_Beomjun {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @Autowired
    private lateinit var passwordEncoder: PasswordEncoder

    @Autowired
    private lateinit var entityManager: EntityManager

    @MockitoBean
    private lateinit var portOneService: PortOneService

    private val objectMapper: ObjectMapper = ObjectMapper().registerModule(JavaTimeModule())

    private var orderId: Long = 0L
    private val rawPassword = "password123!"

    // 다른 테스트 데이터와 중복되지 않도록 고유한 이메일 동적 생성
    private val buyerEmail = "buyer_${UUID.randomUUID()}@test.com"
    private val sellerEmail = "seller_${UUID.randomUUID()}@test.com"

    @BeforeEach
    fun setUp() {
        val encodedPassword = passwordEncoder.encode(rawPassword)
        val seller = encodedPassword?.let { userRepository.save(User.create(sellerEmail, it, "판매자", "서울")) }
        val buyer = encodedPassword?.let { userRepository.save(User.create(buyerEmail, it, "구매자", "부산")) }

        val auction =
            auctionRepository.save(
                Auction(
                    seller = seller!!,
                    title = "나이키 한정판 운동화",
                    description = "상태 A급",
                    imageUrl = "image_url",
                    startPrice = 1000L,
                    currentPrice = 15000L,
                    lastBidder = buyer,
                    bidUnit = 1000,
                    status = AuctionStatus.WON,
                    startedAt = LocalDateTime.now().minusDays(2),
                    endedAt = LocalDateTime.now().minusDays(1),
                ),
            )

        val order =
            orderRepository.save(
                Order(
                    auction = auction,
                    bidder = buyer!!,
                    seller = seller,
                    finalPrice = 15000L,
                    shippingAddress = null,
                    createdAt = LocalDateTime.now(),
                ),
            )

        this.orderId = order.orderId

        entityManager.flush()
        entityManager.clear()
    }

    @Test
    @DisplayName("E2E 시나리오: 구매자가 로그인 후 마이페이지와 주문 상세를 확인하고 배송지 입력 및 결제를 완료한다")
    fun buyerLoginToPaymentFlow() {
        // 1. 로그인 (구매자)
        val loginRequest =
            mapOf(
                "email" to buyerEmail,
                "password" to rawPassword,
            )

        val loginResult =
            mockMvc
                .perform(
                    post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)),
                ).andExpect(status().isOk)
                .andReturn()

        val responseBody = loginResult.response.contentAsString
        val jsonNode = objectMapper.readTree(responseBody)
        val accessToken = jsonNode.path("result").path("accessToken").asText()
        val token = "Bearer $accessToken"

        // 2. 마이페이지 (내 거래 내역) 조회
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("role", "BUYER")
                    .param("filter", "ONGOING")
                    .header("Authorization", token),
            ).andExpect(status().isOk)

        // 3. 주문 상세 조회 (내 주문 검증 겸용)
        mockMvc
            .perform(
                get("/api/orders/$orderId")
                    .header("Authorization", token),
            ).andExpect(status().isOk)

        // 4. 배송지 입력 API 호출
        val addressRequest = OrderAddressRequest("부산광역시 해운대구 마린시티", false)

        mockMvc
            .perform(
                post("/api/orders/$orderId/shipping")
                    .header("Authorization", token)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(addressRequest)),
            ).andExpect(status().isOk)

        // 5. 결제 API 호출
        given(portOneService.accessToken).willReturn("mock-token")
        given(portOneService.getPaymentInfo(anyString(), anyString())).willReturn(
            mapOf(
                "transactions" to
                    listOf(
                        mapOf(
                            "is_primary" to true,
                            "status" to "PAID",
                            "amount" to mapOf("total" to 15000),
                        ),
                    ),
            ),
        )

        val paymentRequest = PaymentRequest(paymentId = "pay_e2e_test_1234")

        mockMvc
            .perform(
                post("/api/orders/$orderId/pay")
                    .header("Authorization", token)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(paymentRequest)),
            ).andExpect(status().isOk)

        org.mockito.Mockito
            .verify(portOneService)
            .accessToken
        org.mockito.Mockito
            .verify(portOneService)
            .getPaymentInfo("pay_e2e_test_1234", "mock-token")

        // 6. 영속성 동기화 후 주문 상태가 결제 완료(PAID)로 변경되었는지 확인
        entityManager.flush()
        entityManager.clear()

        val updatedOrder = orderRepository.findById(orderId).orElseThrow()
        assertEquals(OrderStatus.PAID, updatedOrder.status)
    }
}
