package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
internal class AuctionServiceIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var auctionService: AuctionService

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var seller: User

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        seller = userRepository.save(User.create("query@test.com", "pw", "판매자", "서울"))

        saveAuction("아이폰 15", 1000000L, AuctionStatus.ONGOING, null)
        saveAuction("맥북 프로", 2000000L, AuctionStatus.ONGOING, null)
        saveAuction("갤럭시 S24", 800000L, AuctionStatus.WON, null)
        saveAuction("삭제된 물건", 500000L, AuctionStatus.ONGOING, LocalDateTime.now())
    }

    private fun saveAuction(
        title: String,
        price: Long,
        status: AuctionStatus,
        deletedAt: LocalDateTime?,
    ) {
        val auction =
            Auction(
                null,
                seller,
                title,
                "/images/test.jpg",
                "설명",
                price,
                price,
                null,
                1000,
                status,
                LocalDateTime.now(),
                LocalDateTime.now().plusDays(1),
                0L,
                deletedAt,
            )
        auctionRepository.save(auction)
    }

    @Test
    @DisplayName("통합: 키워드 검색 시 제목에 포함된 경매만 조회되어야 한다")
    fun getAuctions_filterByKeyword() {
        val result: Page<AuctionResponse> =
            auctionService.getAuctions(
                PageRequest.of(0, 10),
                "아이폰",
                null,
                null,
                null,
            )
        assertThat(result.content).hasSize(1)
        assertThat(result.content[0].title).isEqualTo("아이폰 15")
    }

    @Test
    @DisplayName("통합: 가격 범위 지정 시 범위 내의 경매만 조회되어야 한다")
    fun getAuctions_filterByPriceRange() {
        val result: Page<AuctionResponse> =
            auctionService.getAuctions(
                PageRequest.of(0, 10),
                null,
                800000L,
                1500000L,
                listOf(AuctionStatus.ONGOING, AuctionStatus.WON),
            )
        assertThat(result.content).hasSize(2)
    }

    @Test
    @DisplayName("통합: Soft Delete된 데이터는 목록 조회에서 제외되어야 한다")
    fun getAuctions_excludeDeleted() {
        val result: Page<AuctionResponse> =
            auctionService.getAuctions(
                PageRequest.of(0, 10),
                null,
                null,
                null,
                listOf(AuctionStatus.ONGOING),
            )
        assertThat(result.content).hasSize(2)
        assertThat(result.content).noneMatch { a -> a.title == "삭제된 물건" }
    }

    @Test
    @DisplayName("통합: 판매자 본인의 경매 목록을 정확히 가져온다")
    fun getMyAuctions_success() {
        seller.userId?.let { userId ->
            val result: Page<AuctionResponse> = auctionService.getMyAuctions(userId, 0, 10)
            assertThat(result.content).hasSize(3)
        } ?: fail("Seller ID should not be null")
    }
}
