package com.team8.backend.domain.auction.repository

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.auction.entity.AuctionStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.LocalDateTime
import java.util.*

interface AuctionRepository : JpaRepository<Auction, Long>, JpaSpecificationExecutor<Auction> {

    fun findAllByDeletedAtIsNull(pageable: Pageable): Page<Auction>

    /**
     * 마이페이지 내 경매 목록 조회 (판매자 기준, 삭제되지 않은 경매 페이징)
     * 최신 등록순 정렬 및 startedAt 동률 시 보조 정렬 조건(auctionId DESC) 적용
     */
    fun findAllBySeller_UserIdAndDeletedAtIsNullOrderByStartedAtDescAuctionIdDesc(
        userId: Long,
        pageable: Pageable
    ): Page<Auction>

    /**
     * 판매자 기준 마이페이지 경매 단건 상세 조회
     */
    fun findByAuctionIdAndSeller_UserIdAndDeletedAtIsNull(auctionId: Long, userId: Long): Optional<Auction>
    // TODO: BidService 등 타 서비스 레이어 리팩토링 시점에 Nullable(Auction? ) 타입으로 일괄 전환 예정

    /**
     * ID 기반 단건 조회 (Soft Delete 제외)
     */
    fun findByAuctionIdAndDeletedAtIsNull(auctionId: Long): Optional<Auction>
    // TODO: BidService 등 타 서비스 레이어 리팩토링 시점에 Nullable(Auction? ) 타입으로 일괄 전환 예정

    /**
     * 상태가 ONGOING이고 종료 시간이 현재 시간보다 이전인 경매 목록 조회
     */
    fun findByStatusAndEndedAtBeforeAndDeletedAtIsNull(status: AuctionStatus, now: LocalDateTime): List<Auction>

    /**
     * [청크 조회] Slice를 사용하여 마감 대상 경매를 효율적으로 배치 조회
     */
    fun findByStatusAndEndedAtBeforeAndDeletedAtIsNull(
        status: AuctionStatus,
        now: LocalDateTime,
        pageable: Pageable
    ): Slice<Auction>

    /**
     * 조건부 원자적 입찰 업데이트 (Atomic Update)
     * - 신규 입찰가가 현재가보다 높고, 최소 입찰 단위(bid_unit)를 충족할 때만 갱신
     * - 마감 5분 이내 입찰 시 종료 시간을 5분 연장하는 비즈니스 룰을 단일 쿼리로 처리
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
        value = """
            UPDATE auction
            SET current_price  = :newPrice,
                last_bidder_id = :bidderId,
                version        = version + 1,
                ended_at       = CASE
                                   WHEN ended_at < :nowPlus5
                                   THEN :nowPlus5
                                   ELSE ended_at
                                 END
            WHERE auction_id   = :auctionId
              AND :bidderId    != seller_id
              AND :newPrice    > current_price
              AND (:newPrice - current_price) >= bid_unit
              AND status       = 'ONGOING'
              AND ended_at     > :now
              AND deleted_at   IS NULL
        """,
        nativeQuery = true
    )
    fun atomicBidUpdate(
        @Param("auctionId") auctionId: Long,
        @Param("newPrice") newPrice: Long,
        @Param("bidderId") bidderId: Long,
        @Param("now") now: LocalDateTime,
        @Param("nowPlus5") nowPlus5: LocalDateTime
    ): Int
}