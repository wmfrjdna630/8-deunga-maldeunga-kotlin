package com.team8.backend.domain.order.dto.response

import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderStatus
import java.time.LocalDateTime

data class OrderResponse(
    val orderId: Long,
    val auctionId: Long,
    val auctionTitle: String,
    val auctionImageUrl: String?,
    val bidderId: Long,
    val sellerId: Long,
    val finalPrice: Long,
    val status: OrderStatus,
    val shippingAddress: String?,
    val trackingNumber: String?,
    val createdAt: LocalDateTime,
    val paidAt: LocalDateTime?,
    val paymentDeadline: LocalDateTime,
    val deliveryDeadline: LocalDateTime?,
    val version: Long,
) {
    companion object {
        @JvmStatic
        fun from(order: Order): OrderResponse =
            OrderResponse(
                orderId = order.orderId,
                auctionId = order.auction.id,
                auctionTitle = order.auction.title,
                auctionImageUrl = order.auction.imageUrl,
                bidderId = requireNotNull(order.bidder.userId) { "구매자 ID가 존재하지 않습니다." },
                sellerId = requireNotNull(order.seller.userId) { "판매자 ID가 존재하지 않습니다." },
                finalPrice = order.finalPrice,
                status = order.status,
                shippingAddress = order.shippingAddress,
                trackingNumber = order.trackingNumber,
                createdAt = order.createdAt,
                paidAt = order.paidAt,
                paymentDeadline = order.paymentDeadline,
                deliveryDeadline = order.deliveryDeadline,
                version = order.version,
            )
    }
}
