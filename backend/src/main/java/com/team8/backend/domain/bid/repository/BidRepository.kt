package com.team8.backend.domain.bid.repository

import com.team8.backend.domain.bid.entity.Bid
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface BidRepository : JpaRepository<Bid, Long> {

    //  마이페이지에서는 같은 경매에 여러 번 입찰했더라도
    //  경매별 최신 입찰 1건만 조회합니다.
     // 동일 시간 입찰이 있을 수 있어 bidId MAX로 결과를 안정화합니다.
    @Query(
        value = """
            SELECT b FROM Bid b
            JOIN FETCH b.auction a
            JOIN FETCH a.seller
            LEFT JOIN FETCH a.lastBidder
            WHERE b.bidder.userId = :userId
              AND b.bidId = (
                SELECT MAX(b2.bidId)
                FROM Bid b2
                WHERE b2.bidder.userId = :userId
                  AND b2.auction.auctionId = b.auction.auctionId
                  AND b2.bidedAt = (
                    SELECT MAX(b3.bidedAt)
                    FROM Bid b3
                    WHERE b3.bidder.userId = :userId
                      AND b3.auction.auctionId = b.auction.auctionId
                  )
              )
            ORDER BY b.bidedAt DESC, b.bidId DESC
        """,
        countQuery = """
            SELECT COUNT(b)
            FROM Bid b
            WHERE b.bidder.userId = :userId
              AND b.bidId = (
                SELECT MAX(b2.bidId)
                FROM Bid b2
                WHERE b2.bidder.userId = :userId
                  AND b2.auction.auctionId = b.auction.auctionId
                  AND b2.bidedAt = (
                    SELECT MAX(b3.bidedAt)
                    FROM Bid b3
                    WHERE b3.bidder.userId = :userId
                      AND b3.auction.auctionId = b.auction.auctionId
                  )
              )
        """
    )
    fun findLatestByBidderUserId(
        @Param("userId") userId: Long,
        pageable: Pageable
    ): Page<Bid>

    @Query(
        """
            SELECT b FROM Bid b
            JOIN FETCH b.auction a
            JOIN FETCH a.seller
            LEFT JOIN FETCH a.lastBidder
            WHERE b.bidder.userId = :userId
              AND a.auctionId = :auctionId
            ORDER BY b.bidedAt DESC, b.bidId DESC
        """
    )
    fun findAllByBidderUserIdAndAuctionIdOrderByBidedAtDesc(
        @Param("userId") userId: Long,
        @Param("auctionId") auctionId: Long
    ): List<Bid>

    fun findByAuctionAuctionIdOrderByBidedAtDesc(
        auctionId: Long
    ): List<Bid>
}