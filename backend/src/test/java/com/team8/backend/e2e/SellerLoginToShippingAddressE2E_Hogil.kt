package com.team8.backend.e2e

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.response.ApiResponse
import java.time.LocalDateTime
import kotlin.test.Test
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.client.RestTestClient

@Suppress("ktlint:standard:class-naming")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
class SellerLoginToShippingAddressE2E_Hogil(
    @Autowired private val restTestClient: RestTestClient,
    @Autowired private val userRepository: UserRepository,
    @Autowired private val auctionRepository: AuctionRepository,
    @Autowired private val orderRepository: OrderRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
) {
    private lateinit var user: User
    private lateinit var auction: Auction
    private lateinit var order: Order

    @BeforeEach
    fun setUp() {
        orderRepository.deleteAll()
        auctionRepository.deleteAll()
        userRepository.deleteAll()

        user =
            userRepository.save(
                User.create(
                    "test@example.com",
                    passwordEncoder.encode("password1234")!!,
                    "tester",
                    null,
                ),
            )

        auction =
            auctionRepository.save(
                Auction(
                    null,
                    user,
                    "상품",
                    null,
                    null,
                    1000L,
                    1000L,
                    null,
                    100,
                    AuctionStatus.WON,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now(),
                    0L,
                    null,
                ),
            )

        order =
            Order(
                auction = auction,
                bidder = user,
                seller = user,
                finalPrice = 1000L,
                shippingAddress = "주소",
                createdAt = LocalDateTime.now(),
            )

        order.pay(LocalDateTime.now(), "imp_test_full_flow")

        orderRepository.save(order)
    }

    @Test
    fun `로그인 후 송장 입력`() {
        // 1. 로그인 요청 및 토큰 추출
        val loginResponse =
            restTestClient
                .post()
                .uri("/api/users/login")
                .body(LoginRequest("test@example.com", "password1234"))
                .exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<LoginResponse>>() {})
                .returnResult()
                .responseBody

        val accessToken = loginResponse!!.result!!.accessToken

        // 2. 인증 헤더를 포함한 주문 추적 등록 요청 및 검증
        restTestClient
            .post()
            .uri("/api/orders/{orderId}/tracking", order.orderId)
            .headers { headers ->
                headers.setBearerAuth(accessToken)
            }.body(OrderTrackingRequest("random-tracking-number"))
            .exchange()
            .expectStatus()
            .isOk
    }
}
