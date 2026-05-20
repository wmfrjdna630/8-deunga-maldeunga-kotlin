package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import java.time.LocalDateTime
import java.util.Optional
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.BDDMockito.given
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.Mockito.verify
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.junit.jupiter.MockitoSettings
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.quality.Strictness
import org.springframework.context.ApplicationEventPublisher

@ExtendWith(MockitoExtension::class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("BidService createBid → BidEvent 발행 (단위)")
internal class BidServiceCreateBidPublishUnitTest {
    @Mock
    lateinit var bidRepository: BidRepository

    @Mock
    lateinit var auctionRepository: AuctionRepository

    @Mock
    lateinit var userRepository: UserRepository

    @Mock
    lateinit var eventPublisher: ApplicationEventPublisher

    @InjectMocks
    lateinit var bidService: BidService

    private lateinit var seller: User
    private lateinit var bidder: User
    private lateinit var auction: Auction

    @BeforeEach
    fun setUp() {
        seller = mockUser(1L, "seller")
        bidder = mockUser(USER_ID, "bidder")

        auction =
            mockAuction(
                auctionId = AUCTION_ID,
                seller = seller,
                lastBidder = bidder,
                currentPrice = 1000L,
                bidUnit = 500L,
                endedAt = FIXED_END.plusMinutes(30),
            )
    }

    @Test
    @DisplayName("정상 입찰 시 BidEvent 한 건 publish")
    fun createBid_publishesBidEventForRealtimePipeline() {
        // given
        val request =
            BidRequest(
                auctionId = AUCTION_ID,
                bidPrice = 2000L,
            )

        given(
            auctionRepository.findByAuctionIdAndDeletedAtIsNull(AUCTION_ID),
        ).willReturn(auction)

        given(
            userRepository.findById(USER_ID),
        ).willReturn(Optional.of(bidder))

        given(
            bidRepository.save(any()),
        ).willAnswer { invocation ->
            invocation.arguments[0] as Bid
        }

        // when
        val result = bidService.createBid(USER_ID, request)

        // then
        assertThat(result).isNotNull()

        val captor = argumentCaptor<BidEvent>()

        verify(eventPublisher).publishEvent(captor.capture())

        val published = captor.firstValue

        assertThat(published.auctionId).isEqualTo(AUCTION_ID)
        assertThat(published.bidPrice).isEqualTo(2000L)
        assertThat(published.bidderId).isEqualTo(USER_ID)
        assertThat(published.nickname).isEqualTo("bidder")
        assertThat(published.bidedAt).isNotBlank()
    }

    companion object {
        private const val AUCTION_ID = 10L
        private const val USER_ID = 2L

        private val FIXED_END: LocalDateTime =
            LocalDateTime.now().plusDays(1)

        private fun mockUser(
            userId: Long,
            nickname: String,
        ): User {
            val user = Mockito.mock<User>()

            given(user.userId).willReturn(userId)
            given(user.nickname).willReturn(nickname)
            given(user.createdAt).willReturn(FIXED_END)

            return user
        }

        private fun mockAuction(
            auctionId: Long,
            seller: User,
            lastBidder: User,
            currentPrice: Long,
            bidUnit: Long,
            endedAt: LocalDateTime,
        ): Auction {
            val auction = Mockito.mock<Auction>()

            given(auction.id).willReturn(auctionId)
            given(auction.seller).willReturn(seller)
            given(auction.bidUnit).willReturn(bidUnit.toInt())
            given(auction.endedAt).willReturn(endedAt)
            given(auction.status).willReturn(AuctionStatus.ONGOING)
            given(auction.lastBidder).willReturn(lastBidder)

            val currentPriceHolder = longArrayOf(currentPrice)

            given(auction.currentPrice)
                .willAnswer { currentPriceHolder[0] }

            Mockito
                .doAnswer { invocation ->
                    currentPriceHolder[0] = invocation.getArgument(1)
                    null
                }.`when`(auction)
                .placeBid(any(), any())
            return auction
        }
    }
}
