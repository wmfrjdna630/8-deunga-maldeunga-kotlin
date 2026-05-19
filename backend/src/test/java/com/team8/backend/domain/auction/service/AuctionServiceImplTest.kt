package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification

@ExtendWith(MockitoExtension::class)
internal class AuctionServiceImplTest {
    @Mock
    private lateinit var auctionRepository: AuctionRepository

    @Mock
    private lateinit var orderService: OrderService

    @Mock
    private lateinit var eventPublisher: ApplicationEventPublisher

    private lateinit var auctionService: AuctionServiceImpl

    @BeforeEach
    fun setUp() {
        auctionService = AuctionServiceImpl(auctionRepository, orderService, eventPublisher)
    }

    private fun createAuction(
        auctionId: Long = 1L,
        seller: User,
        title: String = "테스트 경매 상품",
    ): Auction =
        Auction(
            auctionId,
            seller,
            title,
            "/images/test_macbook.jpg",
            "M3 Max 최고사양 리팩토링 머신",
            2500000L,
            2500000L,
            null,
            50000,
            AuctionStatus.ONGOING,
            LocalDateTime.now(),
            LocalDateTime.now().plusDays(5),
            0L,
            null,
        )

    @Nested
    @DisplayName("getAuctions 테스트")
    inner class GetAuctionsTest {
        @Test
        fun success() {
            // Given
            val pageable: Pageable = PageRequest.of(0, 10)

            val seller = mock<User>().also { whenever(it.userId).thenReturn(1L) }
            val auction = createAuction(auctionId = 1L, seller = seller, title = "검색어 상품")
            val auctionPage: Page<Auction> = PageImpl(listOf(auction))
            whenever(auctionRepository.findAll(any<Specification<Auction>>(), eq(pageable))).thenReturn(auctionPage)

            // When
            val result: Page<AuctionResponse> = auctionService.getAuctions(pageable, "검색어", 1000L, 5000L, null)

            // Then
            assertThat(result.content).hasSize(1)
            verify(auctionRepository, times(1)).findAll(any<Specification<Auction>>(), eq(pageable))
        }
    }

    @Nested
    @DisplayName("getAuction 테스트")
    inner class GetAuctionTest {
        @Test
        fun success() {
            // Given
            val auctionId = 1L
            val seller = mock<User>().also { whenever(it.userId).thenReturn(1L) }
            val auction = createAuction(auctionId = auctionId, seller = seller)

            whenever(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(auction)

            // When
            val response: AuctionResponse = auctionService.getAuction(auctionId)

            // Then
            assertThat(response).isNotNull
            verify(auctionRepository).findByAuctionIdAndDeletedAtIsNull(auctionId)
        }

        @Test
        fun fail_notFound() {
            // Given
            val auctionId = 999L
            whenever(auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)).thenReturn(null)

            // When & Then
            assertThatThrownBy { auctionService.getAuction(auctionId) }
                .isInstanceOf(CustomException::class.java)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.AUCTION_NOT_FOUND)
        }
    }

    @Nested
    @DisplayName("getMyAuctions 테스트")
    inner class GetMyAuctionsTest {
        @Test
        fun success() {
            // Given
            val userId = 1L
            val seller = mock<User>().also { whenever(it.userId).thenReturn(userId) }
            val auction = createAuction(seller = seller)

            whenever(
                auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                    eq(userId),
                    any(),
                ),
            ).thenReturn(PageImpl(listOf(auction)))

            // When
            val responses: Page<AuctionResponse> = auctionService.getMyAuctions(userId, 0, 10)

            // Then
            assertThat(responses.content).hasSize(1)
            verify(
                auctionRepository,
            ).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(eq(userId), any())
        }
    }

    @Nested
    @DisplayName("getMyAuction 테스트")
    inner class GetMyAuctionTest {
        @Test
        fun success() {
            // Given
            val userId = 1L
            val auctionId = 10L
            val seller = mock<User>().also { whenever(it.userId).thenReturn(userId) }
            val auction = createAuction(auctionId = auctionId, seller = seller)

            whenever(auctionRepository.findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId))
                .thenReturn(auction)

            // When
            val response: AuctionResponse = auctionService.getMyAuction(userId, auctionId)

            // Then
            assertThat(response).isNotNull
            verify(auctionRepository).findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId)
        }
    }
}
