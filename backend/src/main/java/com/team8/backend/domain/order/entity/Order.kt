package com.team8.backend.domain.order.entity

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.user.entity.User
import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.*

@Entity
@Table(name = "orders")
class Order(
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "auction_id", nullable = false, unique = true)
    val auction: Auction,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bidder_id", nullable = false)
    val bidder: User,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seller_id", nullable = false)
    val seller: User,

    @Column(name = "final_price", nullable = false)
    val finalPrice: Long,

    @Column(name = "shipping_address")
    var shippingAddress: String?,

    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "order_id")
    val orderId: Long = 0L

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: OrderStatus = OrderStatus.AWAITING_PAYMENT
        private set

    @Column(name = "payment_deadline")
    var paymentDeadline: LocalDateTime = createdAt.plusHours(48)
        private set

    @Column(name = "paid_at")
    var paidAt: LocalDateTime? = null
        private set

    @Column(name = "tracking_number")
    var trackingNumber: String? = null
        private set

    // 발송 기한
    @Column(name = "delivery_deadline")
    var deliveryDeadline: LocalDateTime? = null
        private set

    @Version // 낙관적 락을 위한 필드 추가
    @Column(name = "version", nullable = false)
    var version: Long = 0L
        private set

    // 포트원 결제 고유 번호 필드 추가
    @Column(name = "payment_id", unique = true)
    var paymentId: String? = null
        private set


    fun pay(paidAt: LocalDateTime, paymentId: String) {
        this.status = OrderStatus.PAID
        this.paidAt = paidAt
        this.paymentId = paymentId // 넘겨받은 고유 번호 저장
        this.deliveryDeadline = paidAt.plusHours(72)
    }

    fun startDelivery(trackingNumber: String) {
        this.status = OrderStatus.DELIVERING
        this.trackingNumber = trackingNumber
    }

    fun completeDelivery() {
        this.status = OrderStatus.DELIVERED
    }

    fun markNotPaid() {
        // 시간 체크
        if (this.status != OrderStatus.AWAITING_PAYMENT ||
            this.paymentDeadline.isAfter(LocalDateTime.now())
        ) {
            return
        }
        this.status = OrderStatus.NOT_PAID
    }

    fun markNotDelivered() {
        // 시간 체크
        val deadline = this.deliveryDeadline
        if (this.status != OrderStatus.PAID || deadline == null || deadline.isAfter(LocalDateTime.now())) {
            return
        }
        this.status = OrderStatus.NOT_DELIVERED
    }

    fun updateShippingAddress(shippingAddress: String) {
        this.shippingAddress = shippingAddress
    }

    // [구매자] 배송지 수정 가능 여부
    val isAddressUpdateEligible: Boolean
        get() = this.status == OrderStatus.AWAITING_PAYMENT || this.status == OrderStatus.PAID

    // [구매자] 권한 체크
    fun isBuyer(userId: Long?): Boolean =
        this.bidder.userId == userId


    // [판매자] 권한 체크
    fun isSeller(userId: Long?): Boolean =
        this.seller.userId == userId


    // [참여자] 권한 체크
    fun isParticipant(userId: Long?): Boolean =
        isBuyer(userId) || isSeller(userId)


    // [구매자] 결제가 완료된 상태인지
    val isAlreadyPaid: Boolean
        get() = EnumSet.of(
            OrderStatus.PAID,
            OrderStatus.DELIVERING,
            OrderStatus.DELIVERED,
            OrderStatus.NOT_DELIVERED
        ).contains(this.status)

    // TODO 테스트 코드 코틀린 변환 후 제거

    companion object {
        @JvmStatic
        fun builder(): OrderBuilder = OrderBuilder()
    }

    class OrderBuilder {
        private var auction: Auction? = null
        private var bidder: User? = null
        private var seller: User? = null
        private var finalPrice: Long? = null
        private var shippingAddress: String? = null
        private var createdAt: LocalDateTime? = null

        fun auction(auction: Auction) = apply { this.auction = auction }
        fun bidder(bidder: User) = apply { this.bidder = bidder }
        fun seller(seller: User) = apply { this.seller = seller }
        fun finalPrice(finalPrice: Long) = apply { this.finalPrice = finalPrice }
        fun shippingAddress(shippingAddress: String?) = apply { this.shippingAddress = shippingAddress }
        fun createdAt(createdAt: LocalDateTime) = apply { this.createdAt = createdAt }

        fun build(): Order {
            return Order(
                auction = auction ?: throw IllegalArgumentException("auction은 필수입니다."),
                bidder = bidder ?: throw IllegalArgumentException("bidder는 필수입니다."),
                seller = seller ?: throw IllegalArgumentException("seller는 필수입니다."),
                finalPrice = finalPrice ?: throw IllegalArgumentException("finalPrice는 필수입니다."),
                shippingAddress = shippingAddress,
                createdAt = createdAt ?: LocalDateTime.now()
            )
        }
    }
}
