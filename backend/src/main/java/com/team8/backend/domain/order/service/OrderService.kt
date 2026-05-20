package com.team8.backend.domain.order.service

import com.team8.backend.domain.auction.entity.Auction
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.user.entity.User
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import java.util.EnumSet
import kotlin.math.min
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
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

    // TODO 이 밑에 코드 나중에 다시 봐야 됨

    // [참여자] 내 거래 내역 조회
    fun getMyOrders(
        userId: Long,
        role: OrderHistoryRole?,
        filter: OrderFilter?,
        page: Int,
        size: Int,
    ): Page<OrderResponse> {
        validatePageRequest(page, size)

        // page/size 기반으로 필요한 구간만 조회하고, 최대 size는 서비스에서 제한합니다.
        val pageRequest = PageRequest.of(page, min(size, MAX_PAGE_SIZE))
        val statuses = getStatuses(filter)

        // role과 filter/status 조건은 Repository에서 Querydsl 조건으로 조합합니다.
        return orderRepository.findMyOrdersByCondition(userId, role, statuses, pageRequest)
    }

    private fun validatePageRequest(
        page: Int,
        size: Int,
    ) {
        if (page < 0 || size < 1) {
            throw CustomException(ErrorCode.INVALID_REQUEST)
        }
    }

    private fun getStatuses(filter: OrderFilter?): Set<OrderStatus>? {
        if (filter == null) {
            // 필터가 없으면 status 조건을 붙이지 않고 역할 조건만으로 전체 거래 이력을 조회합니다.
            return null
        }

        return when (filter) {
            OrderFilter.ONGOING -> ONGOING_STATUSES.toSet()
            OrderFilter.COMPLETED -> COMPLETED_STATUSES.toSet()
        }
    }

    companion object {
        private val ONGOING_STATUSES: MutableSet<OrderStatus> =
            EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING)
        private val COMPLETED_STATUSES: MutableSet<OrderStatus> =
            EnumSet.of(OrderStatus.DELIVERED, OrderStatus.NOT_PAID, OrderStatus.NOT_DELIVERED)
        private const val MAX_PAGE_SIZE = 100
    }
}
