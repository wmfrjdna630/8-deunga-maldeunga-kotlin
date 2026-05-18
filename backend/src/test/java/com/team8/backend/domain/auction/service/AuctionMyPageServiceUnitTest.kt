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
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable

@ExtendWith(MockitoExtension::class)
class AuctionMyPageServiceUnitTest {
    private val auctionRepository = mock(AuctionRepository::class.java)
    private val orderService = mock(OrderService::class.java)
    private val eventPublisher = mock(ApplicationEventPublisher::class.java)
    private val auctionService =
        AuctionServiceImpl(
            auctionRepository,
            orderService,
            eventPublisher,
        )

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    fun `page가 음수이면 예외가 발생한다`() {
        val sellerId = 1L

        assertThatThrownBy { auctionService.getMyAuctions(sellerId, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    fun `size가 0이면 예외가 발생한다`() {
        val sellerId = 1L

        assertThatThrownBy { auctionService.getMyAuctions(sellerId, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    fun `size가 최대값보다 크면 100으로 제한한다`() {
        val sellerId = 1L
        `when`(
            auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId),
                anyPageable(),
            ),
        ).thenReturn(PageImpl(listOf()))

        auctionService.getMyAuctions(sellerId, 0, 101)

        // Service의 최대 size 제한이 Repository에 전달되는 Pageable에 반영되는지 확인합니다.
        val pageableCaptor = ArgumentCaptor.forClass(Pageable::class.java)
        verify(auctionRepository).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
            eq(sellerId),
            capturePageable(pageableCaptor),
        )
        assertThat(pageableCaptor.value.pageNumber).isZero()
        assertThat(pageableCaptor.value.pageSize).isEqualTo(100)
    }

    @Test
    @DisplayName("로그인 사용자 ID와 page 조건으로 내 경매 Repository 메서드를 호출한다")
    fun `로그인 사용자 id와 page 조건으로 repository를 호출한다`() {
        val sellerId = 1L
        `when`(
            auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId),
                anyPageable(),
            ),
        ).thenReturn(PageImpl(listOf()))

        auctionService.getMyAuctions(sellerId, 2, 20)

        // Controller에서 넘어온 page/size 조건이 판매자 기준 Repository 조회로 그대로 이어지는지 검증합니다.
        val pageableCaptor = ArgumentCaptor.forClass(Pageable::class.java)
        verify(auctionRepository).findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
            eq(sellerId),
            capturePageable(pageableCaptor),
        )
        assertThat(pageableCaptor.value.pageNumber).isEqualTo(2)
        assertThat(pageableCaptor.value.pageSize).isEqualTo(20)
    }

    @Test
    @DisplayName("Repository의 Auction Page를 AuctionResponse Page로 변환한다")
    fun `auction page를 auction response page로 변환한다`() {
        val sellerId = 1L
        val auction = mockAuction(sellerId, "내 경매")
        `when`(
            auctionRepository.findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                eq(sellerId),
                anyPageable(),
            ),
        ).thenReturn(PageImpl(listOf(auction)))

        val result: Page<AuctionResponse> = auctionService.getMyAuctions(sellerId, 0, 10)

        // 기존 AuctionResponse DTO 구조는 유지하고 Page 컨테이너만 적용되는지 확인합니다.
        assertThat(result.content).hasSize(1)
        assertThat(result.content.first().sellerId).isEqualTo(sellerId)
        assertThat(result.content.first().title).isEqualTo("내 경매")
    }

    private fun mockAuction(
        sellerId: Long,
        title: String,
    ): Auction {
        val now = LocalDateTime.of(2026, 1, 1, 12, 0)
        val seller = mock(User::class.java)
        val auction = mock(Auction::class.java)

        `when`(seller.userId).thenReturn(sellerId)
        `when`(auction.auctionId).thenReturn(10L)
        `when`(auction.seller).thenReturn(seller)
        `when`(auction.title).thenReturn(title)
        `when`(auction.imageUrl).thenReturn("/img.jpg")
        `when`(auction.description).thenReturn("test auction")
        `when`(auction.startPrice).thenReturn(1_000L)
        `when`(auction.currentPrice).thenReturn(1_000L)
        `when`(auction.lastBidder).thenReturn(null)
        `when`(auction.bidUnit).thenReturn(100)
        `when`(auction.status).thenReturn(AuctionStatus.ONGOING)
        `when`(auction.startedAt).thenReturn(now)
        `when`(auction.endedAt).thenReturn(now.plusDays(1))
        `when`(auction.version).thenReturn(0L)
        `when`(auction.deletedAt).thenReturn(null)

        return auction
    }

    // Mockito matcher/captor는 null을 반환할 수 있어 Kotlin non-null 파라미터용 dummy 값을 돌려줍니다.
    private fun anyPageable(): Pageable {
        any(Pageable::class.java)
        return Pageable.unpaged()
    }

    private fun capturePageable(captor: ArgumentCaptor<Pageable>): Pageable {
        captor.capture()
        return Pageable.unpaged()
    }
}
