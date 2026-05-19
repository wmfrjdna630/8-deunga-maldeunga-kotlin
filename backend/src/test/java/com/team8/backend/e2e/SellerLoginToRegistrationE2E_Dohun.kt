package com.team8.backend.e2e

import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.user.dto.request.LoginRequest
import com.team8.backend.domain.user.dto.response.LoginResponse
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.response.ApiResponse
import java.time.LocalDateTime
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.http.client.MultipartBodyBuilder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.client.RestTestClient

@Suppress("ktlint:standard:class-naming")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureRestTestClient
class SellerLoginToRegistrationE2E_Dohun(
    @Autowired private val restTestClient: RestTestClient,
    @Autowired private val userRepository: UserRepository,
    @Autowired private val auctionRepository: AuctionRepository,
    @Autowired private val passwordEncoder: PasswordEncoder,
) {
    @MockitoBean
    private lateinit var imageService: ImageService

    private lateinit var seller: User
    private val dummyImageUrl = "http://s3.test/auction/dummy.jpg"

    @BeforeEach
    fun setUp() {
        auctionRepository.deleteAll()
        userRepository.deleteAll()

        seller =
            userRepository.save(
                User.create(
                    "seller@test.com",
                    passwordEncoder.encode("Test1234!")!!,
                    "E2E판매자",
                    "서울 강남구",
                ),
            )

        whenever(imageService.upload(any(), any())).thenReturn(dummyImageUrl)
    }

    @Test
    fun `로그인 후 경매 등록`() {
        // 1. 로그인 요청 및 토큰 추출
        val loginResponse =
            restTestClient
                .post()
                .uri("/api/users/login")
                .body(LoginRequest("seller@test.com", "Test1234!"))
                .exchange()
                .expectStatus()
                .isOk
                .expectBody(object : ParameterizedTypeReference<ApiResponse<LoginResponse>>() {})
                .returnResult()
                .responseBody

        val accessToken = loginResponse!!.result!!.accessToken

        // 2. 인증 헤더를 포함한 경매 등록 요청 및 검증
        val body =
            MultipartBodyBuilder()
                .apply {
                    part(
                        "request",
                        """
                        {
                            "title": "E2E 테스트 경매",
                            "description": "E2E 흐름 검증용 경매입니다.",
                            "startPrice": 10000,
                            "bidUnit": 1000,
                            "startedAt": "${LocalDateTime.now().plusHours(1)}",
                            "endedAt": "${LocalDateTime.now().plusDays(3)}"
                        }
                        """.trimIndent(),
                    ).contentType(MediaType.APPLICATION_JSON)
                    part("image", "fake-image-bytes".toByteArray())
                        .contentType(MediaType.IMAGE_JPEG)
                        .filename("test.jpg")
                }.build()

        val auctionResponse =
            restTestClient
                .post()
                .uri("/api/auctions")
                .headers { it.setBearerAuth(accessToken) }
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .exchange()
                .expectStatus()
                .isCreated
                .expectBody(object : ParameterizedTypeReference<ApiResponse<Map<String, Any>>>() {})
                .returnResult()
                .responseBody

        val result = auctionResponse!!.result!!
        assertThat(result["title"]).isEqualTo("E2E 테스트 경매")
        assertThat(result["imageUrl"]).isEqualTo(dummyImageUrl)
    }
}
