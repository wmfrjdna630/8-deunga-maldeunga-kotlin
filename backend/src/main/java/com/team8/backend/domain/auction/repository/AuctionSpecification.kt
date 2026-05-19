package com.team8.backend.domain.auction.repository

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import java.time.LocalDateTime
import org.springframework.data.jpa.domain.Specification

object AuctionSpecification {
    /**
     * 삭제되지 않은(soft delete가 적용되지 않은) 경매 조건
     */
    fun notDeleted(): Specification<Auction> =
        Specification {
            root,
            _,
            cb,
            ->
            cb.isNull(root.get<LocalDateTime?>("deletedAt"))
        }

    /**
     * 특정 경매 상태 목록에 포함되는지 여부 조건
     */
    fun statusIn(statuses: List<AuctionStatus>): Specification<Auction> =
        Specification { root, _, cb ->
            val inClause = cb.`in`(root.get<AuctionStatus>("status"))
            statuses.forEach { inClause.value(it) }
            inClause
        }

    /**
     * 경매 제목에 특정 키워드가 포함되는지 여부 조건 (대소문자 구분 없음)
     */
    fun titleContains(keyword: String): Specification<Auction> =
        Specification { root, _, cb ->
            cb.like(cb.lower(root.get("title")), "%${keyword.lowercase()}%")
        }

    /**
     * 경매 현재가가 최소 금액 이상인지 조건
     */
    fun minPrice(min: Long): Specification<Auction> =
        Specification { root, _, cb -> cb.greaterThanOrEqualTo(root.get("currentPrice"), min) }

    /**
     * 경매 현재가가 최대 금액 이하인지 조건
     */
    fun maxPrice(max: Long): Specification<Auction> =
        Specification { root, _, cb -> cb.lessThanOrEqualTo(root.get("currentPrice"), max) }
}
