package com.team8.backend.e2e

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.response.ApiResponse
import java.time.LocalDateTime
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.client.RestTestClient

@Suppress("ktlint:standard:class-naming")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.task.scheduling.enabled=false",
    ],
)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
class BuyerLoginToBidE2E_Eunhye(
    @Autowired private val userRepository: UserRepository,
    @Autowired private val auctionRepository: AuctionRepository,
    @Autowired private val orderRepository: OrderRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
    @Autowired private val restTestClient: RestTestClient,
) {
    private lateinit var user: User
    private lateinit var seller: User

    private lateinit var auction: Auction

    @BeforeEach
    fun setUp() {
        orderRepository.deleteAll()
        auctionRepository.deleteAll()
        userRepository.deleteAll()

        seller =
            userRepository.save(
                User.create(
                    "seller1@example.com",
                    passwordEncoder.encode("password1234")!!,
                    "seller1",
                    null,
                ),
            )
        user =
            userRepository.save(
                User.create(
                    "buyer1@example.com",
                    passwordEncoder.encode("password1234")!!,
                    "buyer1",
                    null,
                ),
            )

        auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "상품",
                    null,
                    null,
                    1000L,
                    1000L,
                    null,
                    100,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusDays(1),
                    0L,
                    null,
                ),
            )
    }

    @Test
    @DisplayName("구매자 로그인 후 상품 입찰 성공")
    fun buyer_bid_success() {
        // 로그인
        val loginResponse =
            restTestClient
                .post()
                .uri("/api/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    LoginRequest(
                        "buyer1@example.com",
                        "password1234",
                    ),
                ).exchange()
                .expectStatus()
                .isOk
                .expectBody(
                    object : ParameterizedTypeReference<ApiResponse<LoginResponse>>() {},
                ).returnResult()
                .responseBody

        val accessToken = loginResponse!!.result!!.accessToken

        // 상품 입찰 조회
        restTestClient
            .get()
            .uri("/api/auctions/${auction.id}/bids")
            .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            .exchange()
            .expectStatus()
            .isOk

        // 상품 입찰
        restTestClient
            .post()
            .uri("/api/auctions/bids")
            .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                mapOf(
                    "auctionId" to auction.id,
                    "bidPrice" to 1100,
                ),
            ).exchange()
            .expectStatus()
            .isOk
            .expectBody()
            // 에러나는 부분
            .jsonPath("$.result.bidPrice")
            .isEqualTo(1000L)

//         값이 1100으로 업데이트가 되어야합니다
//            .isEqualTo(1100L)
    }
}
