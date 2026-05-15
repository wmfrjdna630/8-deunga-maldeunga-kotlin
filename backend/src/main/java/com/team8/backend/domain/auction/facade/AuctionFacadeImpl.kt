package com.team8.backend.domain.auction.facade

import com.team8.backend.domain.auction.dto.ImageFile
import com.team8.backend.domain.auction.dto.request.AuctionCreateRequest
import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.event.AuctionEvent
import com.team8.backend.domain.auction.event.ImageUploadEvent
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.service.AuctionDomainService
import com.team8.backend.domain.auction.service.ImageService
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.user.repository.UserRepository
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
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
    private val orderService: OrderService
) : AuctionFacade {

    companion object {
        private val log = LoggerFactory.getLogger(AuctionFacadeImpl::class.java)
    }

    @Transactional
    override fun createAuction(userId: Long, request: AuctionCreateRequest, image: ImageFile): AuctionResponse {
        // 이미지가 필수라면 컨트롤러나 앞단에서 검증하지만, 파일이 넘어왔을 때만 업로드하도록 안전하게 처리
        val imageUrl = imageService.upload(image, "auction")
        eventPublisher.publishEvent(ImageUploadEvent(imageUrl))

        val seller = userRepository.findById(userId)
            .orElseThrow { CustomException(ErrorCode.USER_NOT_FOUND) }

        val auction = request.toEntity(seller, imageUrl)
        val savedAuction = auctionDomainService.save(auction)

        return AuctionResponse.from(savedAuction)
    }

    @Transactional
    override fun deleteAuction(userId: Long, auctionId: Long) {
        val auction = auctionDomainService.getById(auctionId)

        if (auction.seller.userId != userId) {
            throw CustomException(ErrorCode.ACCESS_DENIED)
        }
        if (auction.lastBidder != null) {
            throw CustomException(ErrorCode.AUCTION_HAS_BID)
        }

        // 실제 스토리지 파일 삭제
        imageService.delete(auction.imageUrl)
        auctionDomainService.delete(auction)
    }

    @Transactional
    override fun updateAuction(userId: Long, auctionId: Long, request: AuctionUpdateRequest?, image: ImageFile?) {
        val auction = auctionDomainService.getById(auctionId)

        if (auction.seller.userId != userId) {
            throw CustomException(ErrorCode.ACCESS_DENIED)
        }
        if (auction.lastBidder != null) {
            throw CustomException(ErrorCode.AUCTION_HAS_BID)
        }

        val oldImageUrl = auction.imageUrl

        // 새 이미지가 들어온 경우에만 스토리지에 업로드
        val imageUrl = image?.let {
            val newImageUrl = imageService.upload(it, "auction")
            eventPublisher.publishEvent(ImageUploadEvent(newImageUrl))
            newImageUrl
        } ?: oldImageUrl

        // 코틀린 엘비스 연산자(?:)로 자바식 장황한 if-else 3항연산 대치
        val updatedRequest = AuctionUpdateRequest(
            title = request?.title ?: auction.title,
            description = request?.description ?: auction.description,
            imageUrl = imageUrl,
            startPrice = request?.startPrice ?: auction.startPrice,
            bidUnit = request?.bidUnit ?: auction.bidUnit,
            durationInDays = request?.durationInDays
        )

        auction.update(updatedRequest)

        // 진짜로 이미지가 바뀐 경우(새로 업로드된 경우)에만 옛날 이미지를 스토리지에서 삭제
        if (imageUrl != oldImageUrl && !oldImageUrl.isNullOrBlank()) {
            imageService.delete(oldImageUrl)
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    override fun closeAuction(auctionId: Long) {
        val auction = auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)
            .orElseThrow { CustomException(ErrorCode.AUCTION_NOT_FOUND) }

        if (auction.status != AuctionStatus.ONGOING) {
            return
        }

        auction.close()

        if (auction.status == AuctionStatus.WON) {
            orderService.createOrder(auction, auction.lastBidder, auction.currentPrice)
        }

        TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
            override fun afterCommit() {
                eventPublisher.publishEvent(AuctionEvent(auction.auctionId))
            }
        })
    }
}