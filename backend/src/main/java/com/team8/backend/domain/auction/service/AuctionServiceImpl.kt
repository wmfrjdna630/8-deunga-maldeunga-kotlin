package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.response.AuctionResponse
import com.team8.backend.domain.auction.entity.AuctionStatus
import com.team8.backend.domain.auction.repository.AuctionRepository
import com.team8.backend.domain.auction.repository.AuctionSpecification
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class AuctionServiceImpl(
    private val auctionRepository: AuctionRepository,
    private val orderService: OrderService,
    private val eventPublisher: ApplicationEventPublisher,
) : AuctionService {
    override fun getAuctions(
        pageable: Pageable,
        keyword: String?,
        minPrice: Long?,
        maxPrice: Long?,
        statuses: List<AuctionStatus>?,
    ): Page<AuctionResponse> {
        var spec = AuctionSpecification.notDeleted()

        // 코틀린 확장 함수 체이닝으로 자바 스트림 파이프라인을 단 한 줄로 축소
        val allowedStatuses =
            statuses
                ?.filter { it != AuctionStatus.CANCELED }
                ?.ifEmpty { listOf(AuctionStatus.ONGOING) }
                ?: listOf(AuctionStatus.ONGOING)

        spec = spec.and(AuctionSpecification.statusIn(allowedStatuses))

        if (!keyword.isNullOrBlank()) {
            spec = spec.and(AuctionSpecification.titleContains(keyword))
        }
        if (minPrice != null) {
            spec = spec.and(AuctionSpecification.minPrice(minPrice))
        }
        if (maxPrice != null) {
            spec = spec.and(AuctionSpecification.maxPrice(maxPrice))
        }

        // 컴파일 에러 유발하던 자동 변환 버그 수정 및 메서드 참조(::) 활용
        return auctionRepository.findAll(spec, pageable).map(AuctionResponse::from)
    }

    override fun getAuction(auctionId: Long): AuctionResponse {
        val auction =
            auctionRepository.findByAuctionIdAndDeletedAtIsNull(auctionId)
                ?: throw CustomException(ErrorCode.AUCTION_NOT_FOUND)
        return AuctionResponse.from(auction)
    }

    override fun getMyAuctions(
        userId: Long,
        page: Int,
        size: Int,
    ): Page<AuctionResponse> {
        validatePageRequest(page, size)

        // java.lang.Math.min 대신 코틀린 내장 확장함수 coerceAtMost 사용
        val pageRequest = PageRequest.of(page, size.coerceAtMost(MAX_PAGE_SIZE))

        return auctionRepository
            .findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
                userId,
                pageRequest,
            ).map(AuctionResponse::from)
    }

    override fun getMyAuction(
        userId: Long,
        auctionId: Long,
    ): AuctionResponse {
        val auction =
            auctionRepository.findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId, userId)
                ?: throw CustomException(ErrorCode.AUCTION_NOT_FOUND)
        return AuctionResponse.from(auction)
    }

    private fun validatePageRequest(
        page: Int,
        size: Int,
    ) {
        if (page < 0 || size < 1) {
            throw CustomException(ErrorCode.INVALID_REQUEST)
        }
    }

    companion object {
        private const val MAX_PAGE_SIZE = 100
    }
}
