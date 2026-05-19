package com.team8.backend.domain.auction.controller

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.entity.UserPermission
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.greaterThanOrEqualTo
import org.hamcrest.Matchers.hasSize
import org.hamcrest.Matchers.`is`
import org.hamcrest.Matchers.lessThanOrEqualTo
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext

@SpringBootTest
@ActiveProfiles("test")
@Transactional
internal class AuctionControllerTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    companion object {
        private val NOW = LocalDateTime.now()
    }

    @Autowired private lateinit var wac: WebApplicationContext

    @Autowired private lateinit var userRepository: UserRepository

    @Autowired private lateinit var auctionRepository: AuctionRepository
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        mockMvc =
            MockMvcBuilders
                .webAppContextSetup(wac)
                .apply<DefaultMockMvcBuilder>(SecurityMockMvcConfigurers.springSecurity())
                .build()

        val normalUser = userRepository.save(User.create("auction_normal@test.com", "pw", "일반유저", "서울"))
        val sellerUser = User.create("auction_seller@test.com", "pw", "판매자유저", "부산")
        sellerUser.grantPermission(UserPermission.SELLER)
        userRepository.save(sellerUser)

        auctionRepository.save(auction("아이폰 14", 600000L, normalUser))
        auctionRepository.save(auction("맥북 프로", 1200000L, sellerUser))
        auctionRepository.save(auction("에어팟", 150000L, normalUser))
        auctionRepository.save(auction("갤럭시 탭", 300000L, sellerUser))
    }

    private fun auction(
        title: String,
        price: Long,
        seller: User,
    ): Auction =
        Auction(
            null,
            seller,
            title,
            "/img.jpg",
            "설명",
            price,
            price,
            null,
            1000,
            AuctionStatus.ONGOING,
            NOW.plusDays(1),
            NOW.plusDays(3),
            0L,
            null,
        )

    @Test
    @DisplayName("필터 없이 전체 경매 목록 조회")
    fun getAuctions_noFilter_returnsAll() {
        mockMvc
            .perform(get("/api/auctions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
    }

    @Test
    @DisplayName("키워드로 제목 검색")
    fun getAuctions_keyword_returnsMatchingTitle() {
        mockMvc
            .perform(get("/api/auctions").param("keyword", "아이폰"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(1)))
            .andExpect(jsonPath("$.result.content[0].title", `is`("아이폰 14")))
    }

    @Test
    @DisplayName("키워드가 빈 문자열이면 전체 반환")
    fun getAuctions_blankKeyword_returnsAll() {
        mockMvc
            .perform(get("/api/auctions").param("keyword", ""))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
    }

    @Test
    @DisplayName("minPrice 필터로 최소 가격 이상 경매 조회")
    fun getAuctions_minPrice_returnsAboveMinPrice() {
        mockMvc
            .perform(get("/api/auctions").param("minPrice", "300000"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(3)))
            .andExpect(jsonPath("$.result.content[*].currentPrice", everyItem(greaterThanOrEqualTo(300000))))
    }

    @Test
    @DisplayName("maxPrice 필터로 최대 가격 이하 경매 조회")
    fun getAuctions_maxPrice_returnsBelowMaxPrice() {
        mockMvc
            .perform(get("/api/auctions").param("maxPrice", "300000"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(2)))
            .andExpect(jsonPath("$.result.content[*].currentPrice", everyItem(lessThanOrEqualTo(300000))))
    }

    @Test
    @DisplayName("minPrice + maxPrice 범위 필터")
    fun getAuctions_priceRange_returnsInRange() {
        mockMvc
            .perform(get("/api/auctions").param("minPrice", "200000").param("maxPrice", "700000"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(2)))
            .andExpect(jsonPath("$.result.content[*].title", containsInAnyOrder("아이폰 14", "갤럭시 탭")))
    }

    @Test
    @DisplayName("가격 높은순 정렬")
    fun getAuctions_sortByPriceDesc_returnsSortedByPrice() {
        mockMvc
            .perform(get("/api/auctions").param("sort", "currentPrice,desc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content[0].title", `is`("맥북 프로")))
            .andExpect(jsonPath("$.result.content[1].title", `is`("아이폰 14")))
    }

    @Test
    @DisplayName("가격 낮은순 정렬")
    fun getAuctions_sortByPriceAsc_returnsSortedByPrice() {
        mockMvc
            .perform(get("/api/auctions").param("sort", "currentPrice,asc"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content[0].title", `is`("에어팟")))
            .andExpect(jsonPath("$.result.content[1].title", `is`("갤럭시 탭")))
    }

    @Test
    @DisplayName("deletedAt이 있는 경매는 결과에서 제외")
    fun getAuctions_excludesDeletedAuctions() {
        val seller = userRepository.save(User.create("del@test.com", "pw", "삭제유저", null))

        val deleted =
            Auction(
                null,
                seller,
                "삭제된 상품",
                "/img.jpg",
                "삭제됨",
                100000L,
                100000L,
                null,
                1000,
                AuctionStatus.CANCELED,
                NOW.plusDays(1),
                NOW.plusDays(3),
                0L,
                null,
            )
        deleted.withdraw()
        auctionRepository.save(deleted)

        mockMvc
            .perform(get("/api/auctions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
    }

    @Test
    @DisplayName("statuses 미전달 시 ONGOING 경매만 반환")
    fun getAuctions_noStatuses_returnsOnlyOngoing() {
        val seller = userRepository.save(User.create("s2@test.com", "pw", "판매자2", null))
        auctionRepository.save(auctionWithStatus("낙찰 상품", 500000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("유찰 상품", 200000L, seller, AuctionStatus.UNSOLD))

        mockMvc
            .perform(get("/api/auctions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
            .andExpect(jsonPath("$.result.content[*].status", everyItem(`is`("ONGOING"))))
    }

    @Test
    @DisplayName("statuses=WON 이면 낙찰 경매만 반환")
    fun getAuctions_statusWon_returnsOnlyWon() {
        val seller = userRepository.save(User.create("s3@test.com", "pw", "판매자3", null))
        auctionRepository.save(auctionWithStatus("낙찰 상품", 500000L, seller, AuctionStatus.WON))

        mockMvc
            .perform(get("/api/auctions").param("statuses", "WON"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(1)))
            .andExpect(jsonPath("$.result.content[0].status", `is`("WON")))
    }

    @Test
    @DisplayName("statuses=UNSOLD 이면 유찰 경매만 반환")
    fun funGetAuctions_statusUnsold_returnsOnlyUnsold() {
        val seller = userRepository.save(User.create("s4@test.com", "pw", "판매자4", null))
        auctionRepository.save(auctionWithStatus("유찰 상품", 200000L, seller, AuctionStatus.UNSOLD))

        mockMvc
            .perform(get("/api/auctions").param("statuses", "UNSOLD"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(1)))
            .andExpect(jsonPath("$.result.content[0].status", `is`("UNSOLD")))
    }

    @Test
    @DisplayName("statuses=WON,UNSOLD 이면 낙찰/유찰 경매를 함께 반환")
    fun getAuctions_multipleStatuses_returnsWonAndUnsold() {
        val seller = userRepository.save(User.create("s5@test.com", "pw", "판매자5", null))
        auctionRepository.save(auctionWithStatus("낙찰 상품", 500000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("유찰 상품", 200000L, seller, AuctionStatus.UNSOLD))

        mockMvc
            .perform(
                get("/api/auctions")
                    .param("statuses", "WON", "UNSOLD")
                    .param("sort", "currentPrice,desc"),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(2)))
            .andExpect(jsonPath("$.result.content[*].status", containsInAnyOrder("WON", "UNSOLD")))
            .andExpect(jsonPath("$.result.content[0].title", `is`("낙찰 상품")))
    }

    @Test
    @DisplayName("statuses=CANCELED 전달 시 CANCELED는 무시되어 ONGOING만 반환")
    fun getAuctions_statusCanceled_ignoredAndReturnsOngoing() {
        mockMvc
            .perform(get("/api/auctions").param("statuses", "CANCELED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
            .andExpect(jsonPath("$.result.content[*].status", everyItem(`is`("ONGOING"))))
    }

    @Test
    @DisplayName("statuses에 CANCELED와 허용 상태가 함께 있으면 CANCELED만 제외")
    fun getAuctions_statusCanceledWithWon_ignoresCanceledOnly() {
        val seller = userRepository.save(User.create("s6@test.com", "pw", "판매자6", null))
        auctionRepository.save(auctionWithStatus("낙찰 상품", 500000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("취소 상품", 200000L, seller, AuctionStatus.CANCELED))

        mockMvc
            .perform(get("/api/auctions").param("statuses", "CANCELED", "WON"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(1)))
            .andExpect(jsonPath("$.result.content[0].status", `is`("WON")))
            .andExpect(jsonPath("$.result.content[0].title", `is`("낙찰 상품")))
    }

    @Test
    @DisplayName("키워드, 가격 범위, 상태 복합 필터")
    fun getAuctions_combinedFilters_returnsMatchingAuctions() {
        val seller = userRepository.save(User.create("s7@test.com", "pw", "판매자7", null))
        auctionRepository.save(auctionWithStatus("프리미엄 맥북", 1800000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("저가 맥북", 900000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("프리미엄 맥북 케이스", 100000L, seller, AuctionStatus.WON))
        auctionRepository.save(auctionWithStatus("프리미엄 맥북 진행중", 1800000L, seller, AuctionStatus.ONGOING))

        mockMvc
            .perform(
                get("/api/auctions")
                    .param("keyword", "맥북")
                    .param("minPrice", "1000000")
                    .param("maxPrice", "2000000")
                    .param("statuses", "WON"),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(1)))
            .andExpect(jsonPath("$.result.content[0].title", `is`("프리미엄 맥북")))
            .andExpect(jsonPath("$.result.content[0].status", `is`("WON")))
    }

    @Test
    @DisplayName("페이징 파라미터로 요청한 페이지 크기만 반환")
    fun getAuctions_paging_returnsRequestedPage() {
        mockMvc
            .perform(
                get("/api/auctions")
                    .param("page", "1")
                    .param("size", "2")
                    .param("sort", "currentPrice,asc"),
            ).andExpect(status().isOk())
            .andExpect(jsonPath("$.result.totalElements", `is`(4)))
            .andExpect(jsonPath("$.result.number", `is`(1)))
            .andExpect(jsonPath("$.result.size", `is`(2)))
            .andExpect(jsonPath("$.result.content", hasSize<Any>(2)))
            .andExpect(jsonPath("$.result.content[0].title", `is`("아이폰 14")))
            .andExpect(jsonPath("$.result.content[1].title", `is`("맥북 프로")))
    }

    @Test
    @DisplayName("존재하지 않는 status 값이면 400")
    fun getAuctions_invalidStatus_returnsBadRequest() {
        mockMvc
            .perform(get("/api/auctions").param("statuses", "INVALID"))
            .andExpect(status().isBadRequest())
    }

    private fun auctionWithStatus(
        title: String,
        price: Long,
        seller: User,
        status: AuctionStatus,
    ): Auction =
        Auction(
            null,
            seller,
            title,
            "/img.jpg",
            "설명",
            price,
            price,
            null,
            1000,
            status,
            NOW.plusDays(1),
            NOW.plusDays(3),
            0L,
            null,
        )
}
