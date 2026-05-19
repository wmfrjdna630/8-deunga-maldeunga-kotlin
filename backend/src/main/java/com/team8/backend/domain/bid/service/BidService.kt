package com.team8.backend.domain.bid.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.bid.dto.BidRequest
import com.team8.backend.domain.bid.dto.BidResponse
import com.team8.backend.domain.bid.dto.MyBidResponse
import com.team8.backend.domain.bid.entity.Bid
import com.team8.backend.domain.bid.event.BidEvent
import com.team8.backend.domain.bid.repository.BidRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import kotlin.math.min
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class BidService(
    private val bidRepository: BidRepository,
    private val auctionRepository: AuctionRepository,
    private val userRepository: UserRepository,
    private val eventPublisher: ApplicationEventPublisher,
) {
    fun getMyBids(
        userId: Long,
        page: Int,
        size: Int,
    ): Page<MyBidResponse> {
        validatePageRequest(page, size)

        val pageRequest =
            PageRequest.of(
                page,
                min(size, MAX_PAGE_SIZE),
            )

        return bidRepository
            .findLatestByBidderUserId(userId, pageRequest)
            .map(MyBidResponse::from)
    }

    fun getMyBidHistory(
        userId: Long,
        auctionId: Long,
    ): List<MyBidResponse> =
        bidRepository
            .findAllByBidderUserIdAndAuctionIdOrderByBidedAtDesc(
                userId,
                auctionId,
            ).map(MyBidResponse::from)

    private fun validatePageRequest(
        page: Int,
        size: Int,
    ) {
        if (page < 0 || size < 1) {
            throw CustomException(ErrorCode.INVALID_REQUEST)
        }
    }

    @Transactional
    fun createBid(
        userId: Long,
        request: BidRequest,
    ): BidResponse {
        val auction =
            auctionRepository
                .findByAuctionIdAndDeletedAtIsNull(request.auctionId)
                ?: throw CustomException(ErrorCode.AUCTION_NOT_FOUND)

        // 생성마다 User 조회하지 않고 lazy proxy 사용
        val bidder = userRepository.getReferenceById(userId) // nullable이 아니어야함

        validateBid(auction, request, bidder)

        val bid =
            try {
                extendAuctionIfNeeded(auction)
                Bid(bidder, auction, request.bidPrice, LocalDateTime.now()).also(bidRepository::save)
            } catch (e: CustomException) {
                throw e
            } catch (e: Exception) {
                throw CustomException(ErrorCode.INTERNAL_SERVER_ERROR)
            }

        log.info("[BidService] 이벤트발행시작")

        eventPublisher.publishEvent(
            BidEvent(
                auction.id,
                bid.bidPrice,
                bid.bidder.userId!!,
                bid.bidedAt.toString(),
                bidder.nickname,
            ),
        )

        log.info("[BidService] 이벤트발행종료")

        return BidResponse(
            auction.id,
            auction.currentPrice,
            auction.lastBidder?.userId ?: 0,
            auction.lastBidder?.createdAt ?: LocalDateTime.now(),
            auction.lastBidder?.nickname ?: "unknown",
        )
    }

    fun getAuctionBids(auctionId: Long): List<BidResponse> =
        bidRepository
            .findByAuctionAuctionIdOrderByBidedAtDesc(auctionId)
            .map { bid ->
                BidResponse(
                    bid.auction.id,
                    bid.bidPrice,
                    bid.bidder.userId!!,
                    bid.bidedAt,
                    bid.bidder.nickname,
                )
            }

    private fun extendAuctionIfNeeded(auction: Auction) {
        val now = LocalDateTime.now()

        if (
            auction.endedAt
                .minusMinutes(5)
                .isBefore(now)
        ) {
            auction.extendEndTime(5)
        }
    }

    private fun validateBid(
        auction: Auction,
        request: BidRequest,
        bidder: User,
    ) {
        // 1. 경매 종료 여부
        if (
            LocalDateTime.now().isAfter(auction.endedAt) ||
            auction.status != AuctionStatus.ONGOING
        ) {
            throw CustomException(
                ErrorCode.INVALID_AUCTION_STATE,
            )
        }

        // 2. 자기 경매 입찰 금지
        if (
            auction.seller.userId == bidder.userId
        ) {
            throw CustomException(
                ErrorCode.SELF_BIDDING,
            )
        }

        // 3. 현재가보다 높은지
        if (
            request.bidPrice <= auction.currentPrice
        ) {
            throw CustomException(
                ErrorCode.BID_TOO_LOW,
            )
        }

        // 4. 최소 입찰 단위 충족
        if (
            request.bidPrice - auction.currentPrice <
            auction.bidUnit
        ) {
            throw CustomException(
                ErrorCode.INVALID_BID_UNIT,
            )
        }
    }

    /**
     * DB 조건부 원자 UPDATE 기반 입찰
     */
    @Transactional
    fun createBidAtomic(
        userId: Long,
        request: BidRequest,
    ): BidResponse {
        val now = LocalDateTime.now()
        val nowPlus5 = now.plusMinutes(5)

        // ① 원자적 업데이트: WHERE 조건(가격·입찰단위·상태·자기입찰)을 DB가 직렬 보장
        val updated =
            auctionRepository.atomicBidUpdate(
                request.auctionId,
                request.bidPrice,
                userId,
                now,
                nowPlus5,
            )
        if (updated == 0) {
            // ② 실패 시 재조회로 원인 판별 (단순 읽기 — 낙관적 락 충돌 없음)
            val current =
                auctionRepository.findByAuctionIdAndDeletedAtIsNull(request.auctionId)
                    ?: throw CustomException(ErrorCode.AUCTION_NOT_FOUND)

            if (current.status != AuctionStatus.ONGOING || now.isAfter(current.endedAt)) {
                throw CustomException(ErrorCode.INVALID_AUCTION_STATE)
            }

            if (current.seller.userId == userId) {
                throw CustomException(ErrorCode.SELF_BIDDING)
            }

            throw CustomException(ErrorCode.BID_TOO_LOW)
        }
        val auctionRef = auctionRepository.getReferenceById(request.auctionId)

        val bidder = userRepository.getReferenceById(userId)

        val bid = Bid(bidder, auctionRef, request.bidPrice, now)
        bidRepository.save(bid)

        // ④ 이벤트 발행
        eventPublisher.publishEvent(
            BidEvent(
                request.auctionId,
                request.bidPrice,
                userId,
                bid.bidedAt.toString(),
                bidder.nickname,
            ),
        )

        return BidResponse(
            request.auctionId,
            request.bidPrice,
            userId,
            bid.bidedAt,
            bidder.nickname,
        )
    }

    companion object {
        private val log = LoggerFactory.getLogger(BidService::class.java)
        private const val MAX_PAGE_SIZE = 100
    }
}
