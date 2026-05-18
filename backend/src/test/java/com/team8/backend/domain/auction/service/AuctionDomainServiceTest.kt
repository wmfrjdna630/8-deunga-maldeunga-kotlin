package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import java.util.Optional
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(MockitoExtension::class)
internal class AuctionDomainServiceTest {
    @Mock
    private lateinit var auctionRepository: AuctionRepository

    private lateinit var auctionDomainService: AuctionDomainService

    @BeforeEach
    fun setUp() {
        auctionDomainService = AuctionDomainService(auctionRepository)
    }

    private fun createAuction(
        auctionId: Long = 1L,
        seller: User,
        title: String = "테스트 경매 상품",
        startPrice: Long = 500000L,
        currentPrice: Long = 500000L,
        status: AuctionStatus = AuctionStatus.ONGOING,
    ): Auction =
        Auction(
            auctionId,
            seller,
            title,
            "/images/test_iphone.jpg",
            "상태 아주 좋은 리팩토링용 상품",
            startPrice,
            currentPrice,
            null,
            10000,
            status,
            LocalDateTime.now(),
            LocalDateTime.now().plusDays(3),
            0L,
            null,
        )

    @Nested
    @DisplayName("save 테스트")
    inner class SaveTest {
        @Test
        @DisplayName("성공: 경매 엔티티를 저장하고 결과물을 반환한다")
        fun success() {
            val seller = mock<User>()
            val auction = createAuction(seller = seller, title = "갤럭시 탭 리팩토링")

            whenever(auctionRepository.save(any<Auction>())).thenReturn(auction)

            val savedAuction = auctionDomainService.save(auction)

            assertThat(savedAuction).isEqualTo(auction)
            verify(auctionRepository, times(1)).save(auction)
        }
    }

    @Nested
    @DisplayName("getById 테스트")
    inner class GetByIdTest {
        @Test
        @DisplayName("성공: 존재하는 ID로 조회 시 경매 엔티티를 반환한다")
        fun success() {
            val auctionId = 888L
            val seller = mock<User>()
            val auction = createAuction(auctionId = auctionId, seller = seller, title = "맥북 프로")

            whenever(auctionRepository.findById(auctionId)).thenReturn(Optional.of(auction))

            val foundAuction = auctionDomainService.getById(auctionId)

            assertThat(foundAuction).isEqualTo(auction)
            verify(auctionRepository, times(1)).findById(auctionId)
        }

        @Test
        @DisplayName("실패: 존재하지 않는 ID로 조회 시 AUCTION_NOT_FOUND CustomException이 발생한다")
        fun fail_notFound() {
            val auctionId = 999L
            whenever(auctionRepository.findById(auctionId)).thenReturn(Optional.empty())

            assertThatThrownBy { auctionDomainService.getById(auctionId) }
                .isInstanceOf(CustomException::class.java)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.AUCTION_NOT_FOUND)
        }
    }

    @Nested
    @DisplayName("delete 테스트")
    inner class DeleteTest {
        @Test
        @DisplayName("성공: 경매 엔티티를 삭제한다")
        fun success() {
            val seller = mock<User>()
            val auction = createAuction(auctionId = 777L, seller = seller)

            auctionDomainService.delete(auction)

            verify(auctionRepository, times(1)).delete(auction)
        }
    }
}
