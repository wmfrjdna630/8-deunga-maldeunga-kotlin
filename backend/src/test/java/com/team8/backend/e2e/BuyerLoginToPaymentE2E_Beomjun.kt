package com.team8.backend.e2e

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.dto.request.PaymentRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.response.ApiResponse
import java.time.LocalDateTime
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.client.RestTestClient

// 로그인 -> 내 거래 내역 조회 -> 주문 상세 조회 -> 배송지 입력 -> 결제 -> PAID 변경 확인
@Suppress("ktlint:standard:class-naming")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class BuyerLoginToPaymentE2E_Beomjun(
    @Autowired private val restTestClient: RestTestClient,
    @Autowired private val userRepository: UserRepository,
    @Autowired private val auctionRepository: AuctionRepository,
    @Autowired private val orderRepository: OrderRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
) {
    @MockitoBean
    private lateinit var portOneService: PortOneService
    private var orderId: Long = 0L
    private val buyerEmail = "buyer@test.com"
    private val sellerEmail = "seller@test.com"
    private val rawPassword = "password123!"

    @BeforeEach
    fun setUp() {
        orderRepository.deleteAll()
        auctionRepository.deleteAll()
        userRepository.deleteAll()

        val encodedPassword = passwordEncoder.encode(rawPassword)!!
        val seller = userRepository.save(User.create(sellerEmail, encodedPassword, "판매자", "서울"))
        val buyer = userRepository.save(User.create(buyerEmail, encodedPassword, "구매자", "부산"))

        val auction =
            auctionRepository.save(
                Auction(
                    seller = seller,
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
                    bidder = buyer,
                    seller = seller,
                    finalPrice = 15000L,
                    shippingAddress = null,
                    createdAt = LocalDateTime.now(),
                ),
            )

        this.orderId = order.orderId
    }

    @Test
    @DisplayName("E2E 시나리오: 구매자가 로그인 후 마이페이지와 주문 상세를 확인하고 배송지 입력 및 결제를 완료한다")
    fun buyerLoginToPaymentFlow() {
        // 1. 로그인 (구매자)
        val loginResponse =
            restTestClient
                .post()
                .uri("/api/users/login")
                .body(LoginRequest(buyerEmail, rawPassword))
                .exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<LoginResponse>>() {})
                .returnResult()
                .responseBody

        val accessToken = loginResponse!!.result!!.accessToken

        // 2. 마이페이지 (내 거래 내역) 조회
        restTestClient
            .get()
            .uri { uriBuilder ->
                uriBuilder
                    .path("/api/orders/me")
                    .queryParam("role", "BUYER")
                    .queryParam("filter", "ONGOING")
                    .build()
            }.headers { it.setBearerAuth(accessToken) }
            .exchange()
            .expectStatus()
            .isOk

        // 3. 주문 상세 조회 (내 주문 검증 겸용)
        restTestClient
            .get()
            .uri("/api/orders/{orderId}", orderId)
            .headers { it.setBearerAuth(accessToken) }
            .exchange()
            .expectStatus()
            .isOk

        // 4. 배송지 입력 API 호출
        val addressRequest = OrderAddressRequest("부산광역시 해운대구 마린시티", false)

        restTestClient
            .post()
            .uri("/api/orders/{orderId}/shipping", orderId)
            .headers { it.setBearerAuth(accessToken) }
            .body(addressRequest)
            .exchange()
            .expectStatus()
            .isOk

        // 5. 결제 API 호출 (외부 API는 Mock 처리)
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

        restTestClient
            .post()
            .uri("/api/orders/{orderId}/pay", orderId)
            .headers { it.setBearerAuth(accessToken) }
            .body(paymentRequest)
            .exchange()
            .expectStatus()
            .isOk

        org.mockito.Mockito
            .verify(portOneService)
            .accessToken
        org.mockito.Mockito
            .verify(portOneService)
            .getPaymentInfo("pay_e2e_test_1234", "mock-token")

        // 6. 주문 상태가 결제 완료(PAID)로 변경되었는지 확인
        val updatedOrder = orderRepository.findById(orderId).orElseThrow()
        assertEquals(OrderStatus.PAID, updatedOrder.status)
    }
}
