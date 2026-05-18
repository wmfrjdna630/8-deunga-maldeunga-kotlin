package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.MyBidResponse
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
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
class BidMyPageServiceUnitTest {
    private val bidRepository = mock(BidRepository::class.java)
    private val auctionRepository = mock(AuctionRepository::class.java)
    private val userRepository = mock(UserRepository::class.java)
    private val eventPublisher = mock(ApplicationEventPublisher::class.java)
    private val bidService =
        BidService(
            bidRepository,
            auctionRepository,
            userRepository,
            eventPublisher,
        )

    @Test
    @DisplayName("page가 음수이면 INVALID_REQUEST 예외가 발생한다")
    fun `page가 음수이면 예외가 발생한다`() {
        val userId = 1L

        assertThatThrownBy { bidService.getMyBids(userId, -1, 10) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 0이면 INVALID_REQUEST 예외가 발생한다")
    fun `size가 0이면 예외가 발생한다`() {
        val userId = 1L

        assertThatThrownBy { bidService.getMyBids(userId, 0, 0) }
            .isInstanceOf(CustomException::class.java)
            .extracting { e -> (e as CustomException).errorCode }
            .isEqualTo(ErrorCode.INVALID_REQUEST)
    }

    @Test
    @DisplayName("size가 최대 허용값보다 크면 100으로 제한해서 Repository에 전달한다")
    fun `size가 최대값보다 크면 100으로 제한한다`() {
        val userId = 1L
        `when`(bidRepository.findLatestByBidderUserId(eq(userId), anyPageable()))
            .thenReturn(PageImpl<Bid>(emptyList()))

        bidService.getMyBids(userId, 0, 101)

        // Service가 page/size를 검증한 뒤 최대 size 100을 적용해 Repository로 넘기는지 확인합니다.
        val pageableCaptor = ArgumentCaptor.forClass(Pageable::class.java)
        verify(bidRepository).findLatestByBidderUserId(eq(userId), capturePageable(pageableCaptor))
        assertThat(pageableCaptor.value.pageSize).isEqualTo(100)
        assertThat(pageableCaptor.value.pageNumber).isZero()
    }

    @Test
    @DisplayName("로그인 사용자 ID와 page 조건으로 최신 입찰 Repository 메서드를 호출한다")
    fun `로그인 사용자 id와 page 조건으로 repository를 호출한다`() {
        val userId = 1L
        `when`(bidRepository.findLatestByBidderUserId(eq(userId), anyPageable()))
            .thenReturn(PageImpl<Bid>(emptyList()))

        bidService.getMyBids(userId, 2, 20)

        // 로그인 사용자 ID와 page 조건이 경매별 최신 입찰 조회 Repository 메서드로 전달되는지 검증합니다.
        val pageableCaptor = ArgumentCaptor.forClass(Pageable::class.java)
        verify(bidRepository).findLatestByBidderUserId(eq(userId), capturePageable(pageableCaptor))
        assertThat(pageableCaptor.value.pageNumber).isEqualTo(2)
        assertThat(pageableCaptor.value.pageSize).isEqualTo(20)
    }

    @Test
    @DisplayName("Repository의 Bid Page를 MyBidResponse Page로 변환한다")
    fun `bid page를 my bid response page로 변환한다`() {
        val userId = 1L
        val bid = mockBid(userId, 10L, 2_000L)
        `when`(bidRepository.findLatestByBidderUserId(eq(userId), anyPageable()))
            .thenReturn(PageImpl(listOf(bid)))

        val result: Page<MyBidResponse> = bidService.getMyBids(userId, 0, 10)

        // 기존 MyBidResponse DTO 구조는 유지하고 Page 컨테이너만 적용되는지 확인합니다.
        assertThat(result.content).hasSize(1)
        assertThat(result.content.first().auctionId).isEqualTo(10L)
        assertThat(result.content.first().myBidPrice).isEqualTo(2_000L)
    }

    private fun mockBid(
        bidderId: Long,
        auctionId: Long,
        bidPrice: Long,
    ): Bid {
        val now = LocalDateTime.of(2026, 1, 1, 12, 0)
        val bidder = mock(User::class.java)
        val seller = mockUser(99L, "seller")
        val auction = mock(Auction::class.java)
        val bid = mock(Bid::class.java)

        `when`(bidder.userId).thenReturn(bidderId)
        `when`(auction.auctionId).thenReturn(auctionId)
        `when`(auction.title).thenReturn("테스트 경매")
        `when`(auction.imageUrl).thenReturn("/img.jpg")
        `when`(auction.currentPrice).thenReturn(3_000L)
        `when`(auction.status).thenReturn(AuctionStatus.ONGOING)
        `when`(auction.seller).thenReturn(seller)
        `when`(auction.lastBidder).thenReturn(bidder)
        `when`(auction.endedAt).thenReturn(now.plusDays(1))

        `when`(bid.bidId).thenReturn(1L)
        `when`(bid.auction).thenReturn(auction)
        `when`(bid.bidPrice).thenReturn(bidPrice)
        `when`(bid.bidedAt).thenReturn(now)

        return bid
    }

    private fun mockUser(
        userId: Long,
        nickname: String,
    ): User {
        val user = mock(User::class.java)
        `when`(user.userId).thenReturn(userId)
        `when`(user.nickname).thenReturn(nickname)
        return user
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
