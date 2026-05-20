package com.team8.backend.domain.order.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class OrderService(
    private val orderRepository: OrderRepository,
) {
    // 경매 낙찰 시 주문 생성
    @Transactional
    fun createOrder(
        auction: Auction,
        bidder: User,
        finalPrice: Long,
    ): Order {
        val order =
            Order(
                auction = auction,
                bidder = bidder,
                seller = auction.seller,
                finalPrice = finalPrice,
                shippingAddress = bidder.address,
            )
        return orderRepository.save(order)
    }

    // 공통 조회 로직
    fun getOrderOrThrow(orderId: Long): Order =
        orderRepository.findByIdOrNull(orderId)
            ?: throw CustomException(ErrorCode.ORDER_NOT_FOUND)

    // [구매자] 배송지 수정
    @Transactional
    fun updateAddress(
        order: Order,
        newAddress: String,
    ) = order.updateShippingAddress(newAddress)

    // [구매자] 결제 처리 (AWAITING_PAYMENT -> PAID)
    @Transactional
    fun processPayment(
        order: Order,
        paymentId: String,
    ) = order.pay(LocalDateTime.now(), paymentId)

    // [판매자] 송장 번호 등록 및 배송 시작 (PAID-> DELIVERING)
    @Transactional
    fun processShipping(
        order: Order,
        trackingNumber: String,
    ) = order.startDelivery(trackingNumber)

    // 레디스 결제 기한 마감
    @Transactional
    fun handlePaymentTimeout(orderId: Long) {
        val order =
            orderRepository.findByIdOrNull(orderId)
                ?: return

        order.markNotPaid()
    }

    // 레디스 발송 기한 마감
    @Transactional
    fun handleShippingTimeout(orderId: Long) {
        val order =
            orderRepository.findByIdOrNull(orderId)
                ?: return
        order.markNotDelivered()
    }
}
