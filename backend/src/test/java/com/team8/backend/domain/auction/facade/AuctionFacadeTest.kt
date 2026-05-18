package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.scheduler.OrderScheduler
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import jakarta.persistence.EntityManager
import java.io.ByteArrayInputStream
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.transaction.TestTransaction
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuctionFacadeTest {
    @Autowired private lateinit var auctionFacade: AuctionFacade

    @Autowired private lateinit var auctionRepository: AuctionRepository

    @Autowired private lateinit var userRepository: UserRepository

    @Autowired private lateinit var orderRepository: OrderRepository

    @Autowired private lateinit var entityManager: EntityManager

    @MockitoBean private lateinit var imageService: ImageService

    @MockitoBean private lateinit var orderScheduler: OrderScheduler

    private lateinit var seller: User
    private lateinit var mockImage: ImageFile
    private val dummyImageUrl = "http://s3.url/test.jpg"

    @BeforeEach
    fun setUp() {
        seller = userRepository.save(User.create("seller@test.com", "pw", "판매자", "서울"))
        mockImage =
            ImageFile(
                inputStream = ByteArrayInputStream("test content".toByteArray()),
                originalFilename = "test.jpg",
                contentType = "image/jpeg",
                size = 12L,
            )
        whenever(imageService.upload(any(), any())).thenReturn(dummyImageUrl)
    }

    @Test
    @DisplayName("통합: 경매 등록 후 DB에 정상 저장되는지 확인")
    fun createAuction_Integration() {
        val request =
            AuctionCreateRequest(
                title = "테스트 경매",
                description = "설명",
                startPrice = 10000L,
                bidUnit = 1000,
                startedAt = LocalDateTime.now().plusDays(1),
                endedAt = LocalDateTime.now().plusDays(2),
            )

        val sellerId = requireNotNull(seller.userId) { "seller.userId가 null입니다" }
        val response: AuctionResponse = auctionFacade.createAuction(sellerId, request, mockImage)

        val auctionId = requireNotNull(response.auctionId) { "response.auctionId가 null입니다" }
        val saved = auctionRepository.findById(auctionId).orElseThrow()
        assertThat(saved.title).isEqualTo("테스트 경매")
        assertThat(saved.imageUrl).isEqualTo(dummyImageUrl)
    }

    @Test
    @DisplayName("통합: 경매 수정 시 DB 데이터가 변경되는지 확인")
    fun updateAuction_Integration() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "원래 제목",
                    dummyImageUrl,
                    null, // 널 방어벽을 위해 가짜 이미지 주소 주입
                    10000L,
                    10000L,
                    null,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusDays(1),
                    0L,
                    null,
                ),
            )

        val updateRequest =
            AuctionUpdateRequest(
                title = "수정된 제목",
                description = "수정된 설명",
                imageUrl = null,
                startPrice = 20000L,
                bidUnit = 2000,
                durationInDays = 1L,
            )

        val sellerId = requireNotNull(seller.userId) { "seller.userId가 null입니다" }
        val auctionId = requireNotNull(auction.auctionId) { "auction.auctionId가 null입니다" }

        auctionFacade.updateAuction(sellerId, auctionId, updateRequest, null)

        val updated = auctionRepository.findById(auctionId).orElseThrow()
        assertThat(updated.title).isEqualTo("수정된 제목")
        assertThat(updated.startPrice).isEqualTo(20000L)
    }

    @Test
    @DisplayName("통합: 경매 삭제 시 Soft Delete가 작동하는지 확인")
    fun deleteAuction_Integration() {
        val auction =
            auctionRepository.save(
                Auction(
                    null,
                    seller,
                    "삭제될 경매",
                    dummyImageUrl,
                    null, // 널 방어벽을 위해 가짜 이미지 주소 주입
                    10000L,
                    10000L,
                    null,
                    1000,
                    AuctionStatus.ONGOING,
                    LocalDateTime.now(),
                    LocalDateTime.now().plusDays(1),
                    0L,
                    null,
                ),
            )

        val sellerId = requireNotNull(seller.userId) { "seller.userId가 null입니다" }
        val auctionId = requireNotNull(auction.auctionId) { "auction.auctionId가 null입니다" }

        auctionFacade.deleteAuction(sellerId, auctionId)

        val found = auctionRepository.findById(auctionId).orElse(null)
        assertThat(found == null || found.deletedAt != null).isTrue()
    }

    @Test
    @DisplayName("통합: 경매 마감 시 낙찰자가 있으면 주문이 생성되는지 확인")
    fun closeAuction_Integration() {
        // 1. Given
        val bidder = userRepository.save(User.create("bidder_win@test.com", "pw", "입찰자", "경기"))

        val auction =
            Auction(
                null,
                seller,
                "마감 테스트",
                dummyImageUrl,
                null, // 향후를 위해 일관성 있게 주입 추가
                10000L,
                15000L,
                bidder,
                1000,
                AuctionStatus.ONGOING,
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().minusMinutes(1),
                0L,
                null,
            )

        val savedAuction = auctionRepository.saveAndFlush(auction)
        val auctionId = requireNotNull(savedAuction.auctionId) { "savedAuction.auctionId가 null입니다" }

        TestTransaction.flagForCommit()
        TestTransaction.end()

        // 3. When
        auctionFacade.closeAuction(auctionId)

        // 4. Then
        TestTransaction.start()

        val result = auctionRepository.findById(auctionId).orElseThrow()
        assertThat(result.status).isEqualTo(AuctionStatus.WON)

        val orderExists =
            orderRepository
                .findAll()
                .any { it.auction.auctionId == auctionId }
        assertThat(orderExists).isTrue()
    }
}
