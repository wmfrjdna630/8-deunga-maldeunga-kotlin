package com.team8.backend.domain.bid.repository;

import com.team8.backend.domain.bid.entity.Bid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BidRepository extends JpaRepository<Bid, Long> {

    // 마이페이지에서는 같은 경매에 여러 번 입찰했더라도 경매별 최신 입찰 1건만 보여줍니다.
    // 최신 시간이 같을 수 있어 bidId가 가장 큰 입찰을 한 번 더 선택해 결과를 안정화합니다.
    // countQuery도 같은 조건을 써야 PageResponse의 totalElements가 content 기준과 일치합니다.
    @Query(value = """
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
            SELECT COUNT(b) FROM Bid b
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
            """)
    Page<Bid> findLatestByBidderUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT b FROM Bid b
            JOIN FETCH b.auction a
            JOIN FETCH a.seller
            LEFT JOIN FETCH a.lastBidder
            WHERE b.bidder.userId = :userId
              AND a.auctionId = :auctionId
            ORDER BY b.bidedAt DESC, b.bidId DESC
            """)
    List<Bid> findAllByBidderUserIdAndAuctionIdOrderByBidedAtDesc(
            @Param("userId") Long userId,
            @Param("auctionId") Long auctionId
    );

    List<Bid> findByAuction_AuctionIdOrderByBidedAtDesc(Long auctionId);

}
