package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.auction.event.ImageUploadEvent
import com.team8.backend.domain.auction.queue.AuctionDelayQueueManager
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.AuctionDomainService
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.order.queue.OrderDelayQueueManager
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

@Service
class AuctionFacadeImpl(
    private val auctionDomainService: AuctionDomainService,
    private val imageService: ImageService,
    private val userRepository: UserRepository,
    private val eventPublisher: ApplicationEventPublisher,
    private val auctionRepository: AuctionRepository,
    private val orderService: OrderService,
    private val auctionDelayQueueManager: AuctionDelayQueueManager,
    private val orderDelayQueueManager: OrderDelayQueueManager,
) : AuctionFacade {
    companion object {
        private val log = LoggerFactory.getLogger(AuctionFacadeImpl::class.java)
    }

    @Transactional
    override fun createAuction(
        userId: Long,
        request: AuctionCreateRequest,
        image: ImageFile,
    ): AuctionResponse {
        val imageUrl = imageService.upload(image, "auction")
        eventPublisher.publishEvent(ImageUploadEvent(imageUrl))

        val seller =
            userRepository
                .findById(userId)
                .orElseThrow { CustomException(ErrorCode.USER_NOT_FOUND) }

        val auction = request.toEntity(seller, imageUrl)
        val savedAuction = auctionDomainService.save(auction)

        // 경매 마감 시간까지의 남은 초 계산하여 Redis 예약
        val now = LocalDateTime.now()
        val delaySeconds = ChronoUnit.SECONDS.between(now, savedAuction.endedAt)

        if (delaySeconds >= 0) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        auctionDelayQueueManager.reserveAuctionClose(savedAuction.id, delaySeconds + 1)
                        log.info("경매 {}번 마감 예약 ({}초 뒤)", savedAuction.id, delaySeconds + 1)
                    }
                },
            )
        }

        return AuctionResponse.from(savedAuction)
    }

    @Transactional
    override fun deleteAuction(
        userId: Long,
        auctionId: Long,
    ) {
        val auction = auctionDomainService.getById(auctionId)

        if (auction.seller.userId != userId) {
            throw CustomException(ErrorCode.ACCESS_DENIED)
        }
        if (auction.lastBidder != null) {
            throw CustomException(ErrorCode.AUCTION_HAS_BID)
        }

        auction.imageUrl?.let { imageService.delete(it) }
        auctionDomainService.delete(auction)

        // Redis 마감 예약 취소
        auctionDelayQueueManager.cancelAuctionClose(auctionId)
        log.info("경매 {}번 삭제: 마감 예약 취소 완료", auctionId)
    }

    @Transactional
    override fun updateAuction(
        userId: Long,
        auctionId: Long,
        request: AuctionUpdateRequest?,
        image: ImageFile?,
    ) {
        val auction = auctionDomainService.getById(auctionId)

        if (auction.seller.userId != userId) {
            throw CustomException(ErrorCode.ACCESS_DENIED)
        }
        if (auction.lastBidder != null) {
            throw CustomException(ErrorCode.AUCTION_HAS_BID)
        }

        val oldImageUrl = auction.imageUrl

        val imageUrl =
            image?.let {
                val newImageUrl = imageService.upload(it, "auction")
                eventPublisher.publishEvent(ImageUploadEvent(newImageUrl))
                newImageUrl
            } ?: oldImageUrl

        val updatedRequest =
            AuctionUpdateRequest(
                title = request?.title ?: auction.title,
                description = request?.description ?: auction.description,
                imageUrl = imageUrl,
                startPrice = request?.startPrice ?: auction.startPrice,
                bidUnit = request?.bidUnit ?: auction.bidUnit,
                durationInDays = request?.durationInDays,
            )

        auction.update(updatedRequest)

        if (imageUrl != oldImageUrl && !oldImageUrl.isNullOrBlank()) {
            imageService.delete(oldImageUrl)
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    override fun closeAuction(auctionId: Long) {
        val auction =
            auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)
                ?: throw CustomException(ErrorCode.AUCTION_NOT_FOUND)

        if (auction.status != AuctionStatus.ONGOING) {
            return
        }

        auction.close()

        if (auction.status == AuctionStatus.WON) {
            val order = orderService.createOrder(auction, auction.winner, auction.currentPrice)

            // 결제 마감 기한을 기준으로 초 단위 계산
            val delaySeconds = ChronoUnit.SECONDS.between(LocalDateTime.now(), order.paymentDeadline)

            // 변경: DB 커밋 성공 시에만 Redis 결제 제한 시간 예약 및 이벤트 발행 수행 (정합성 보장)
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        orderDelayQueueManager.reservePaymentTimeout(order.orderId, delaySeconds + 1)
                        log.info("주문 {}번 결제 기한 예약 ({}초 뒤)", order.orderId, delaySeconds + 1)

                        eventPublisher.publishEvent(AuctionEvent(auction.id))
                    }
                },
            )
        } else {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        eventPublisher.publishEvent(AuctionEvent(auction.id))
                    }
                },
            )
        }
    }
}
