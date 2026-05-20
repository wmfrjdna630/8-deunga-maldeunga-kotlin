package com.team8.backend.domain.order.facade

import com.team8.backend.domain.order.dto.payment.PaymentProvider
import com.team8.backend.domain.order.dto.request.OrderAddressRequest
import com.team8.backend.domain.order.dto.request.OrderTrackingRequest
import com.team8.backend.domain.order.dto.response.OrderResponse
import com.team8.backend.domain.order.entity.Order
import com.team8.backend.domain.order.entity.OrderFilter
import com.team8.backend.domain.order.entity.OrderHistoryRole
import com.team8.backend.domain.order.entity.OrderStatus
import com.team8.backend.domain.order.queue.OrderDelayQueueManager
import com.team8.backend.domain.order.repository.OrderRepository
import com.team8.backend.domain.order.service.OrderService
import com.team8.backend.domain.order.service.payment.PaymentStrategyFactory
import com.team8.backend.domain.order.validator.OrderAddressValidator
import com.team8.backend.domain.order.validator.OrderPaymentValidator
import com.team8.backend.domain.order.validator.OrderShippingValidator
import com.team8.backend.domain.order.validator.authority.OrderParticipantAuthorityValidator
import com.team8.backend.domain.user.service.UserService
import com.team8.backend.global.exception.CustomException
import com.team8.backend.global.exception.ErrorCode
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.EnumSet
import kotlin.math.min
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class OrderFacade(
    private val orderService: OrderService,
    private val userService: UserService,
    private val orderAddressValidator: OrderAddressValidator,
    private val paymentValidator: OrderPaymentValidator,
    private val paymentStrategyFactory: PaymentStrategyFactory,
    private val shippingValidator: OrderShippingValidator,
    private val orderParticipantAuthorityValidator: OrderParticipantAuthorityValidator,
    private val orderDelayQueueManager: OrderDelayQueueManager,
    private val orderRepository: OrderRepository,
) {
    // [참여자] 주문 상세 조회
    fun getOrder(
        orderId: Long,
        userId: Long,
    ): OrderResponse {
        val order = orderService.getOrderOrThrow(orderId)
        // [참여자] 권한 체크
        orderParticipantAuthorityValidator.validate(order, userId)
        return OrderResponse.from(order)
    }

    // [구매자] 배송 정보 입력
    @Transactional
    fun updateAddress(
        orderId: Long,
        request: OrderAddressRequest,
        userId: Long,
    ) {
        // 낙관성 락을 적용한 주문 조회 로직
        val order = orderService.getOrderOrThrow(orderId)

        // [구매자] 배송지 수정 가능 여부 및 권한 검증
        orderAddressValidator.validate(order, userId)

        // 배송지 수정 적용
        orderService.updateAddress(order, request.shippingAddress)

        // 주문 과정에서 기본 배송지로 저장 요청 시 업데이트
        if (request.saveAsDefault) {
            userService.updateDefaultAddress(userId, request.shippingAddress)
        }
    }

    // [구매자] 결제 처리 (AWAITING_PAYMENT -> PAID)
    @Transactional
    fun payOrder(
        orderId: Long,
        paymentId: String,
        provider: PaymentProvider,
        userId: Long,
    ) {
        log.info("[Payment-Start] PC 결제 요청 - orderId: $orderId, paymentId: $paymentId, userId: $userId")

        // 낙관성 락을 적용한 주문 조회 로직
        val order = orderService.getOrderOrThrow(orderId)

        // [구매자] 결제 가능 여부 및 권한 체크
        paymentValidator.validate(order, userId)

        // [공통] 외부 결제 정보 검증 및 주문 처리
        validateAndProcessPayment(order, paymentId, provider)
    }

    // [판매자] 송장 번호 등록 및 배송 시작 (PAID -> DELIVERING)
    @Transactional
    fun registerTracking(
        orderId: Long,
        request: OrderTrackingRequest,
        userId: Long,
    ) {
        // 낙관성 락을 적용한 주문 조회 로직
        val order = orderService.getOrderOrThrow(orderId)

        // [판매자] 송장 등록 가능 여부 및 본인 확인 검증
        shippingValidator.validate(order, userId)

        // [판매자] 송장 번호 등록 및 배송 상태 업데이트
        orderService.processShipping(order, request.trackingNumber)

        orderDelayQueueManager.cancelShippingTimeout(order.orderId)
    }

    // [시스템] 모바일 리다이렉트 및 웹훅 처리 (AWAITING_PAYMENT -> PAID)
    @Transactional
    fun handleExternalPaymentNotification(
        orderId: Long,
        paymentId: String,
        provider: PaymentProvider,
    ) {
        log.info("[Payment-Start] 외부 결제 알림 수신 - Order: $orderId, PaymentId: $paymentId")

        // 낙관성 락을 적용한 주문 조회 로직
        val order = orderService.getOrderOrThrow(orderId)

        // 이미 결제 완료된 건은 즉시 종료 (중복 처리 방지)
        if (order.status == OrderStatus.PAID) {
            log.info("[Payment-Skip] 이미 결제 완료된 주문입니다. - Order: $orderId")
            return
        }

        // [공통] 외부 결제 정보 검증 및 주문 처리
        validateAndProcessPayment(order, paymentId, provider)
    }

    // [공통] 외부 결제 정보 검증 및 주문 처리
    private fun validateAndProcessPayment(
        order: Order,
        paymentId: String,
        provider: PaymentProvider,
    ) {
        log.info("[Payment-Validation] 결제 데이터 검증 시작 - Order: ${order.orderId}, PaymentId: $paymentId")

        // 요청된 PG사(provider)에 맞는 결제 전략 객체 동적 획득
        val paymentStrategy = paymentStrategyFactory.getStrategy(provider)

        // 외부 PG사 API를 호출하여 결제 내역 조회 및 시스템 내부 공통 규격으로 변환
        val paymentInfo = paymentStrategy.getPaymentInfo(paymentId)

        // 외부 결제 결과 데이터 검증 (실결제 완료 상태 확인)
        if (!paymentInfo.isPaid) {
            log.warn("[Payment-Fail] 결제가 완료되지 않은 상태입니다.")
            throw CustomException(ErrorCode.INVALID_ORDER_STATE) // 400-6
        }

        // 결제 금액 불일치 검증 (위변조 확인)
        if (order.finalPrice != paymentInfo.paidAmount) {
            log.warn("[Payment-Fail] 결제 금액 불일치 - DB: ${order.finalPrice}, PG: ${paymentInfo.paidAmount}")
            throw CustomException(ErrorCode.PAYMENT_AMOUNT_MISMATCH) // 400-26
        }

        // [구매자] 결제 처리 및 상태 업데이트 (AWAITING_PAYMENT -> PAID)
        orderService.processPayment(order, paymentId)
        orderDelayQueueManager.cancelPaymentTimeout(order.orderId)

        // 발송 기한 마감을 기준으로 남은 초 계산
        val deadline = order.deliveryDeadline ?: LocalDateTime.now().plusHours(72)
        val delaySeconds = ChronoUnit.SECONDS.between(LocalDateTime.now(), deadline)

        // Redis 예약 (검증 로직 통과를 위해 1초 여유)
        orderDelayQueueManager.reserveShippingTimeout(order.orderId, delaySeconds + 1)

        log.info("[Payment-Success] 검증 및 상태 업데이트 완료 - Order: ${order.orderId}, 발송 기한 알람: ${delaySeconds + 1}초 뒤")
    }

    // [참여자] 내 거래 내역 조회
    @Transactional(readOnly = true)
    fun getMyOrders(
        userId: Long,
        role: OrderHistoryRole?,
        filter: OrderFilter?,
        page: Int,
        size: Int,
    ): Page<OrderResponse> {
        validatePageRequest(page, size)

        val pageRequest = PageRequest.of(page, min(size, MAX_PAGE_SIZE))
        val statuses = getStatuses(filter)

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

    private fun getStatuses(filter: OrderFilter?): Set<OrderStatus>? =
        when (filter) {
            null -> null
            OrderFilter.ONGOING -> ONGOING_STATUSES.toSet()
            OrderFilter.COMPLETED -> COMPLETED_STATUSES.toSet()
        }

    companion object {
        private val log = LoggerFactory.getLogger(OrderFacade::class.java)

        private val ONGOING_STATUSES: Set<OrderStatus> =
            EnumSet.of(OrderStatus.AWAITING_PAYMENT, OrderStatus.PAID, OrderStatus.DELIVERING)

        private val COMPLETED_STATUSES: Set<OrderStatus> =
            EnumSet.of(OrderStatus.DELIVERED, OrderStatus.NOT_PAID, OrderStatus.NOT_DELIVERED)

        private const val MAX_PAGE_SIZE = 100
    }
}
