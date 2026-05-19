package com.team8.backend.domain.auction.controller

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserRole
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.security.CustomUserDetails
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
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
class AuctionMyPageControllerTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var sellerDetails: CustomUserDetails
    private lateinit var seller: User

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        seller = userRepository.save(User.create("auction-controller-seller@test.com", "pw", "seller", "Seoul"))
        val otherSeller = userRepository.save(User.create("auction-controller-other@test.com", "pw", "other", "Seoul"))
        sellerDetails = CustomUserDetails(seller.userId!!, seller.email, UserRole.ROLE_USER, seller.nickname)

        val startedAt = LocalDateTime.of(2026, 1, 1, 10, 0)

        // 로그인 사용자가 등록한 삭제되지 않은 경매 3건
        auctionRepository.save(createAuction(seller, "seller auction 1", startedAt))
        auctionRepository.save(createAuction(seller, "seller auction 2", startedAt))
        auctionRepository.save(createAuction(seller, "seller auction 3", startedAt))

        // 다른 사용자의 경매와 soft delete된 경매는 /me 결과에서 제외되어야 한다.
        auctionRepository.save(createAuction(otherSeller, "other seller auction", startedAt.plusDays(1)))

        val deleted = createAuction(seller, "deleted seller auction", startedAt.plusDays(2))
        deleted.withdraw()
        auctionRepository.save(deleted)
    }

    @Test
    @DisplayName("GET /api/auctions/me는 로그인 사용자의 경매를 PageResponse로 반환한다")
    fun `로그인 사용자의 경매를 page response로 반환한다`() {
        // PageResponse의 content와 page 메타데이터가 함께 내려오는지 Controller 응답 구조를 검증합니다.
        mockMvc
            .perform(
                get("/api/auctions/me")
                    .param("page", "0")
                    .param("size", "2")
                    .with(SecurityMockMvcRequestPostProcessors.user(sellerDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(2)))
            .andExpect(jsonPath("$.result.page", `is`(0)))
            .andExpect(jsonPath("$.result.size", `is`(2)))
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.totalPages", `is`(2)))
            .andExpect(jsonPath("$.result.hasNext", `is`(true)))
            .andExpect(jsonPath("$.result.content[0].sellerId", `is`(seller.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[1].sellerId", `is`(seller.userId!!.toInt())))
    }

    @Test
    @DisplayName("GET /api/auctions/me는 다른 사용자 경매와 삭제된 경매를 제외한다")
    fun `다른 사용자 경매와 삭제된 경매를 제외한다`() {
        // /me는 로그인 사용자가 판매자인 경매만 보여주고, soft delete된 경매는 제외해야 합니다.
        mockMvc
            .perform(
                get("/api/auctions/me")
                    .param("page", "0")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(sellerDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(3)))
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.content[0].sellerId", `is`(seller.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[1].sellerId", `is`(seller.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[2].sellerId", `is`(seller.userId!!.toInt())))
            .andExpect(jsonPath("$.result.content[0].deletedAt").doesNotExist())
            .andExpect(jsonPath("$.result.content[1].deletedAt").doesNotExist())
            .andExpect(jsonPath("$.result.content[2].deletedAt").doesNotExist())
    }

    @Test
    @DisplayName("GET /api/auctions/me page=1 size=2이면 두 번째 페이지를 반환한다")
    fun `page 1 size 2이면 두 번째 페이지를 반환한다`() {
        // page/size 요청값이 Service까지 전달되어 두 번째 페이지 메타데이터로 응답되는지 확인합니다.
        mockMvc
            .perform(
                get("/api/auctions/me")
                    .param("page", "1")
                    .param("size", "2")
                    .with(SecurityMockMvcRequestPostProcessors.user(sellerDetails)),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()", `is`(1)))
            .andExpect(jsonPath("$.result.page", `is`(1)))
            .andExpect(jsonPath("$.result.size", `is`(2)))
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.totalPages", `is`(2)))
            .andExpect(jsonPath("$.result.hasPrevious", `is`(true)))
            .andExpect(jsonPath("$.result.hasNext", `is`(false)))
    }

    @Test
    @DisplayName("GET /api/auctions/me page가 음수이면 400 응답을 반환한다")
    fun `page가 음수이면 400을 반환한다`() {
        mockMvc
            .perform(
                get("/api/auctions/me")
                    .param("page", "-1")
                    .param("size", "10")
                    .with(SecurityMockMvcRequestPostProcessors.user(sellerDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code", `is`("400-1")))
    }

    @Test
    @DisplayName("GET /api/auctions/me size가 0이면 400 응답을 반환한다")
    fun `size가 0이면 400을 반환한다`() {
        mockMvc
            .perform(
                get("/api/auctions/me")
                    .param("page", "0")
                    .param("size", "0")
                    .with(SecurityMockMvcRequestPostProcessors.user(sellerDetails)),
            ).andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code", `is`("400-1")))
    }

    private fun createAuction(
        seller: User,
        title: String,
        startedAt: LocalDateTime,
    ): Auction =
        Auction(
            null,
            seller,
            title,
            "/img.jpg",
            "test auction",
            1_000L,
            1_000L,
            null,
            100,
            AuctionStatus.ONGOING,
            startedAt,
            startedAt.plusDays(1),
            0L,
            null,
        )
}
