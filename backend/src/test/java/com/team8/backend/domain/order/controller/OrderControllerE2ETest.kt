package com.team8.backend.domain.order.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.dto.request.PaymentRequest
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.security.CustomUserDetails
import java.time.LocalDateTime
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
internal class OrderControllerE2ETest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var orderRepository: OrderRepository

    @MockitoBean
    private lateinit var portOneService: PortOneService

    // ObjectMapper는 빈 주입 대신 직접 생성하여 의존성 문제를 해결합니다.
    private val objectMapper: ObjectMapper = ObjectMapper().registerModule(JavaTimeModule())

    private lateinit var testUser: CustomUserDetails
    private var orderId: Long = 0L

    @BeforeEach
    fun setUp() {
        // 1. 테스트 유저 생성
        val user = userRepository.save(User.create("test@t.com", "pw", "테스트유저", "서울"))
        testUser = CustomUserDetails(user.userId!!, user.email, UserRole.ROLE_USER, user.nickname)

        // 2. 경매 및 주문 생성
        val a =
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

        val o =
            orderRepository.save(
                Order(
                    auction = a,
                    bidder = user,
                    seller = user,
                    finalPrice = 1000L,
                    shippingAddress = "주소",
                    createdAt = LocalDateTime.now(),
                ),
            )

        this.orderId = o.orderId
    }

    @Test
    @DisplayName("주문 상세 조회 API 테스트")
    fun getOrder_ApiTest() {
        mockMvc
            .perform(
                get("/api/orders/$orderId")
                    .with(user(testUser)),
            ).andExpect(status().isOk())
    }

    @Test
    @DisplayName("배송 정보 입력 API 테스트")
    fun updateAddress_ApiTest() {
        val request = OrderAddressRequest("서울시 강남구", false)

        mockMvc
            .perform(
                post("/api/orders/$orderId/shipping")
                    .with(user(testUser))
                    .with(csrf()) // 보안 설정 때문에 POST에는 CSRF 토큰이 필요합니다.
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)),
            ).andExpect(status().isOk())
    }

    @Test
    @DisplayName("결제 API 테스트")
    fun payOrder_ApiTest() {
        // PortOne Mock Setup
        given(portOneService.accessToken).willReturn("mock-token")
        given(
            portOneService.getPaymentInfo(anyString(), anyString()),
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

        val request = PaymentRequest("payment_id_test")

        mockMvc
            .perform(
                post("/api/orders/$orderId/pay")
                    .with(user(testUser))
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)),
            ).andExpect(status().isOk())
    }

    @Test
    @DisplayName("내 거래 내역 조회 API 테스트")
    fun getMyOrders_ApiTest() {
        mockMvc
            .perform(
                get("/api/orders/me")
                    .param("role", "BUYER")
                    .param("filter", "ONGOING")
                    .with(user(testUser)),
            ).andExpect(status().isOk())
    }

    @Test
    @DisplayName("[시스템] 모바일 결제 성공 시 주문 완료 페이지로 리다이렉트되어야 한다")
    fun handleMobileRedirect_Success_ApiTest() {
        // given
        given(portOneService.accessToken).willReturn("mock-token")
        given(
            portOneService.getPaymentInfo(anyString(), anyString()),
        ).willReturn(
            mapOf(
                "transactions" to
                    listOf(
                        mapOf<String, Any?>(
                            "is_primary" to true,
                            "status" to "PAID",
                            "amount" to mapOf("total" to 1000),
                        ),
                    ),
            ),
        )

        // when & then
        mockMvc
            .perform(
                get("/api/orders/payment/mobile-result")
                    .param("payment_id", "pay_mobile_123")
                    .param("merchant_uid", "order_$orderId")
                    .param("imp_success", "true"),
            ).andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("http://localhost:3000/orders/$orderId/success"))
    }

    @Test
    @DisplayName("[시스템] 모바일 결제 실패 시 주문 실패 페이지로 리다이렉트되어야 한다")
    fun handleMobileRedirect_Fail_ApiTest() {
        // when & then: imp_success를 false로 보냈을 때
        mockMvc
            .perform(
                get("/api/orders/payment/mobile-result")
                    .param("merchant_uid", "order_$orderId")
                    .param("imp_success", "false"),
            ).andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("http://localhost:3000/orders/$orderId/failure"))
    }
}
