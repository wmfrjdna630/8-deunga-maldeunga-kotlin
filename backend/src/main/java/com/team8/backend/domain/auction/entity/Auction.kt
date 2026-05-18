package com.team8.backend.domain.auction.entity

import com.team8.backend.domain.auction.dto.request.AuctionUpdateRequest
import com.team8.backend.domain.user.entity.User
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.time.LocalDateTime

@Entity
@Table(name = "auction")
class Auction(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "auction_id")
    val auctionId: Long? = null,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id", nullable = false)
    val seller: User,
    title: String,
    imageUrl: String? = null,
    description: String? = null,
    startPrice: Long,
    currentPrice: Long,
    lastBidder: User? = null,
    bidUnit: Int,
    status: AuctionStatus = AuctionStatus.ONGOING,
    startedAt: LocalDateTime,
    endedAt: LocalDateTime,
    version: Long = 0L,
    deletedAt: LocalDateTime? = null,
) {
    val id: Long
        get() = requireNotNull(auctionId) { "영속화되지 않은 경매 엔티티는 ID를 참조할 수 없습니다." }

    val winner: User
        get() = requireNotNull(lastBidder) { "낙찰자가 존재하지 않는 경매입니다." }

    @Column(nullable = false)
    var title: String = title
        private set

    @Column(name = "image_url")
    var imageUrl: String? = imageUrl
        private set

    var description: String? = description
        private set

    @Column(name = "start_price", nullable = false)
    var startPrice: Long = startPrice
        private set

    @Column(name = "current_price", nullable = false)
    var currentPrice: Long = currentPrice
        private set

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_bidder_id")
    var lastBidder: User? = lastBidder
        private set

    @Column(name = "bid_unit", nullable = false)
    var bidUnit: Int = bidUnit
        private set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: AuctionStatus = status
        private set

    @Column(name = "started_at", nullable = false)
    var startedAt: LocalDateTime = startedAt
        private set

    @Column(name = "ended_at", nullable = false)
    var endedAt: LocalDateTime = endedAt
        private set

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = version
        private set

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = deletedAt
        private set

    // ── 비즈니스 로직 ───────────────────────────────────────────
    fun placeBid(
        bidder: User,
        bidPrice: Long,
    ) {
        this.lastBidder = bidder
        this.currentPrice = bidPrice
    }

    fun withdraw() {
        this.deletedAt = LocalDateTime.now()
        this.status = AuctionStatus.CANCELED
    }

    fun update(request: AuctionUpdateRequest) {
        this.title = request.title ?: this.title
        this.description = request.description ?: this.description
        this.imageUrl = request.imageUrl ?: this.imageUrl
        this.startPrice = request.startPrice ?: this.startPrice
        this.bidUnit = request.bidUnit ?: this.bidUnit
        this.currentPrice = request.startPrice ?: this.currentPrice

        request.durationInDays?.let {
            this.endedAt = this.startedAt.plusDays(it.toLong())
        }
    }

    fun extendEndTime(minutes: Long) {
        this.endedAt = this.endedAt.plusMinutes(minutes)
    }

    fun markWon() {
        this.status = AuctionStatus.WON
    }

    fun markUnsold() {
        this.status = AuctionStatus.UNSOLD
    }

    fun cancel() {
        this.status = AuctionStatus.CANCELED
    }

    fun softDelete(deletedAt: LocalDateTime) {
        this.deletedAt = deletedAt
    }

    fun close() {
        if (this.status != AuctionStatus.ONGOING || this.endedAt.isAfter(LocalDateTime.now())) {
            return
        }
        if (this.lastBidder != null) {
            markWon()
        } else {
            markUnsold()
        }
    }
}
