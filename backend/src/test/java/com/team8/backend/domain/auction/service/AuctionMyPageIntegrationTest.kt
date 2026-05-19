package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import com.team8.backend.support.DatabaseCleaner
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.Page
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuctionMyPageIntegrationTest {
    @Autowired
    private lateinit var databaseCleaner: DatabaseCleaner

    @Autowired
    private lateinit var auctionService: AuctionService

    @Autowired
    private lateinit var auctionRepository: AuctionRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    private lateinit var seller: User
    private lateinit var sellerAuction1: Auction
    private lateinit var sellerAuction2: Auction
    private lateinit var sellerAuction3: Auction

    @BeforeEach
    fun setUp() {
        databaseCleaner.clean()

        seller = userRepository.save(User.create("auction-my-seller@test.com", "pw", "seller", "Seoul"))
        val otherSeller = userRepository.save(User.create("auction-my-other@test.com", "pw", "other", "Seoul"))

        val sameStartedAt = LocalDateTime.of(2026, 1, 1, 10, 0)

        // startedAt이 같을 때 auctionId desc 보조 정렬까지 확인하기 위해 같은 시간으로 저장한다.
        sellerAuction1 = auctionRepository.save(createAuction(seller, "seller auction 1", sameStartedAt))
        sellerAuction2 = auctionRepository.save(createAuction(seller, "seller auction 2", sameStartedAt))
        sellerAuction3 = auctionRepository.save(createAuction(seller, "seller auction 3", sameStartedAt))

        auctionRepository.save(createAuction(otherSeller, "other seller auction", sameStartedAt.plusDays(1)))

        val deleted = createAuction(seller, "deleted seller auction", sameStartedAt.plusDays(2))
        deleted.withdraw()
        auctionRepository.save(deleted)
    }

    @Test
    @DisplayName("로그인 사용자가 seller인 삭제되지 않은 경매만 auctionId 내림차순으로 조회한다")
    fun `로그인 사용자가 seller인 삭제되지 않은 경매만 조회한다`() {
        val result: Page<AuctionResponse> = auctionService.getMyAuctions(seller.userId!!, 0, 10)

        // startedAt이 같은 데이터에서는 auctionId desc 보조 정렬로 페이지 순서가 안정적으로 유지되어야 합니다.
        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.content)
            .extracting("auctionId")
            .containsExactly(
                sellerAuction3.auctionId,
                sellerAuction2.auctionId,
                sellerAuction1.auctionId,
            )
        assertThat(result.content)
            .extracting("title")
            .doesNotContain("other seller auction", "deleted seller auction")
        assertThat(result.content)
            .extracting("deletedAt")
            .containsOnlyNulls()
    }

    @Test
    @DisplayName("다른 사용자가 등록한 경매는 조회되지 않는다")
    fun `다른 사용자가 등록한 경매는 조회되지 않는다`() {
        val result: Page<AuctionResponse> = auctionService.getMyAuctions(seller.userId!!, 0, 10)

        assertThat(result.content)
            .extracting("sellerId")
            .containsOnly(seller.userId)
        assertThat(result.content)
            .extracting("title")
            .doesNotContain("other seller auction")
    }

    @Test
    @DisplayName("page=0 size=2이면 첫 페이지 2건과 total 정보를 반환한다")
    fun `page 0 size 2이면 첫 페이지 2건과 total 정보를 반환한다`() {
        val result: Page<AuctionResponse> = auctionService.getMyAuctions(seller.userId!!, 0, 2)

        // content는 현재 페이지 크기만큼만 내려오지만 totalElements는 삭제/타 판매자 제외 후 전체 건수를 의미합니다.
        assertThat(result.content).hasSize(2)
        assertThat(result.totalElements).isEqualTo(3)
        assertThat(result.totalPages).isEqualTo(2)
        assertThat(result.hasNext()).isTrue()
        assertThat(result.content)
            .extracting("auctionId")
            .containsExactly(sellerAuction3.auctionId, sellerAuction2.auctionId)
    }

    @Test
    @DisplayName("page=1 size=2이면 두 번째 페이지 1건을 반환한다")
    fun `page 1 size 2이면 두 번째 페이지 1건을 반환한다`() {
        val result: Page<AuctionResponse> = auctionService.getMyAuctions(seller.userId!!, 1, 2)

        assertThat(result.content).hasSize(1)
        assertThat(result.content.first().auctionId).isEqualTo(sellerAuction1.auctionId)
    }

    @Test
    @DisplayName("size가 100보다 크면 100으로 제한한다")
    fun `size가 100보다 크면 100으로 제한한다`() {
        val result: Page<AuctionResponse> = auctionService.getMyAuctions(seller.userId!!, 0, 101)

        assertThat(result.size).isEqualTo(100)
        assertThat(result.totalElements).isEqualTo(3)
    }

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    fun `page가 음수이면 invalid request 예외가 발생한다`() {
        assertThatThrownBy { auctionService.getMyAuctions(seller.userId!!, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 1보다 작으면 INVALID_REQUEST 예외가 발생한다")
    fun `size가 1보다 작으면 invalid request 예외가 발생한다`() {
        assertThatThrownBy { auctionService.getMyAuctions(seller.userId!!, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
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
