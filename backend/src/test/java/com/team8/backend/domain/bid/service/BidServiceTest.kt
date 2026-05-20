package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.order.service.PortOneService
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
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
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.BDDMockito.given
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.ApplicationEventPublisher
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import software.amazon.awssdk.services.s3.S3Client

@SpringBootTest
@ActiveProfiles("test")
internal class BidServiceTest {
    @MockitoBean
    lateinit var portOneService: PortOneService

    @MockitoBean
    lateinit var s3Client: S3Client

    @Autowired
    lateinit var bidService: BidService

    @MockitoBean
    lateinit var bidRepository: BidRepository

    @MockitoBean
    lateinit var auctionRepository: AuctionRepository

    @MockitoBean
    lateinit var userRepository: UserRepository

    @MockitoBean
    lateinit var eventPublisher: ApplicationEventPublisher

    private lateinit var seller: User
    private lateinit var bidder: User
    private lateinit var auction: Auction
    private lateinit var bid: Bid

    @BeforeEach
    fun setUp() {
        seller = mockUser(1L, "seller")

        bidder =
            mockUser(
                USER_ID,
                "bidder",
            )

        auction =
            mockAuction(
                auctionId = AUCTION_ID,
                seller = seller,
                currentPrice = 1000L,
                bidUnit = 500L,
                endedAt = FIXED_TIME.plusMinutes(30),
            )

        bid =
            mockBid(
                bidId = 1L,
                bidder = bidder,
                auction = auction,
                bidPrice = 1100L,
                bidedAt = FIXED_TIME,
            )
    }

    @Nested
    @DisplayName("입찰생성")
    inner class CreateBid {
        @Test
        @DisplayName("정상 입찰 → 저장")
        fun success() {
            val req =
                BidRequest(
                    AUCTION_ID,
                    2000L,
                )

            given(
                auctionRepository.findByAuctionIdAndDeletedAtIsNull(
                    AUCTION_ID,
                ),
            ).willReturn(auction)

            given(
                userRepository.findById(USER_ID),
            ).willReturn(Optional.of(bidder))

            given(
                bidRepository.save(any()),
            ).willAnswer { invocation ->
                invocation.arguments[0] as Bid
            }

            val result =
                bidService.createBid(USER_ID, req)

            assertThat(result).isNotNull()

            val bidCaptor =
                ArgumentCaptor.forClass(Bid::class.java)

            Mockito
                .verify(bidRepository)
                .save(bidCaptor.capture())

            assertThat(
                bidCaptor.value.bidPrice,
            ).isEqualTo(2000L)
        }
    }

    @Test
    @DisplayName("존재하지 않는 사용자 → 예외 발생")
    fun fail_user_not_found() {
        val req =
            BidRequest(
                AUCTION_ID,
                2000L,
            )

        given(
            auctionRepository.findByAuctionIdAndDeletedAtIsNull(
                AUCTION_ID,
            ),
        ).willReturn(auction)

        given(
            userRepository.findById(USER_ID),
        ).willReturn(Optional.empty())

        assertThatThrownBy {
            bidService.createBid(USER_ID, req)
        }.isInstanceOf(CustomException::class.java)
            .hasMessage(ErrorCode.USER_NOT_FOUND.message)
    }

    private fun mockUser(
        userId: Long,
        nickname: String,
    ): User {
        val user = Mockito.mock(User::class.java)

        given(user.userId)
            .willReturn(userId)

        given(user.nickname)
            .willReturn(nickname)

        given(user.createdAt)
            .willReturn(FIXED_TIME)

        return user
    }

    private fun mockAuction(
        auctionId: Long,
        seller: User,
        currentPrice: Long,
        bidUnit: Long,
        endedAt: LocalDateTime,
    ): Auction {
        val auction =
            Mockito.mock(Auction::class.java)

        given(auction.auctionId)
            .willReturn(auctionId)

        given(auction.seller)
            .willReturn(seller)

        given(auction.currentPrice)
            .willReturn(currentPrice)

        given(auction.bidUnit)
            .willReturn(bidUnit.toInt())

        val holder = arrayOf(endedAt)

        given(auction.endedAt)
            .willAnswer { holder[0] }

        Mockito
            .doAnswer { invocation ->

                holder[0] =
                    holder[0].plusMinutes(
                        invocation.getArgument(0),
                    )

                null
            }.`when`(auction)
            .extendEndTime(anyLong())

        given(auction.lastBidder)
            .willReturn(seller)

        given(auction.status)
            .willReturn(AuctionStatus.ONGOING)

        return auction
    }

    private fun mockBid(
        bidId: Long,
        bidder: User,
        auction: Auction,
        bidPrice: Long,
        bidedAt: LocalDateTime,
    ): Bid {
        val bid =
            Mockito.mock(Bid::class.java)

        given(bid.bidId)
            .willReturn(bidId)

        given(bid.bidder)
            .willReturn(bidder)

        given(bid.auction)
            .willReturn(auction)

        given(bid.bidPrice)
            .willReturn(bidPrice)

        given(bid.bidedAt)
            .willReturn(bidedAt)

        return bid
    }

    companion object {
        private const val USER_ID = 2L
        private const val AUCTION_ID = 10L

        private val FIXED_TIME: LocalDateTime =
            LocalDateTime.now().plusDays(1)
    }
}
